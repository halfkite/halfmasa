package io.github.halfmasa.xaerobinding.feature.voxy;

//#if MC == 26.3
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.function.LongToIntFunction;
import java.util.zip.CRC32C;

/** Storage only. One section in, one complete Voxy section out, including lighting on air. */
public final class VoxySectionCodec
{
    public static final int OTHER = 0;
    public static final int WATER = 1;
    public static final int ROCK = 2;

    private static final int EDGE = 32;
    private static final int PLANE = EDGE * EDGE;
    private static final int SIZE = PLANE * EDGE;
    private static final int CHUNK_EDGE = 16;
    private static final int MAGIC = 0x484D5601; // HMV, format 1
    private static final int PARENT_MAGIC = 0x484D5602; // Lossless L1–4, with a checksummed child mask.
    private static final int HEADER = Integer.BYTES + Short.BYTES;
    private static final int CHECKSUM = Integer.BYTES;
    private static final int RAW_BYTES = SIZE * Long.BYTES;
    private static final long BLOCK_MASK = 0xfffffL << 27; // Voxy Mapper 0.2.20-beta
    private static final int LIGHT_SHIFT = 56;
    private static final int GRADIENT = 0x80;
    private static final ThreadLocal<Encoder> ENCODER = ThreadLocal.withInitial(Encoder::new);

    private VoxySectionCodec() {}

    /** Writes a big-endian frame at the current position. The caller owns the snapshot. */
    public static int encode(long[] snapshot, ByteBuffer out, LongToIntFunction classify)
    {
        if (snapshot.length != SIZE) throw new IllegalArgumentException("Expected a 32³ section");
        Encoder encoder = ENCODER.get();
        encoder.distinct = 0;
        Arrays.fill(encoder.slots, (short) 0);
        for (int i = 0; i < SIZE; i++) encoder.ids[i] = (short) encoder.intern(snapshot[i], classify);
        return writeFrame(encoder, out, false, (byte) 0);
    }

    /**
     * Voxy 0.2.20-beta's SaveLoadSystem3 writes a key, metadata, 32³ indices and a long palette.
     * Reuse this immutable snapshot for both candidates, even when an import is still editing
     * the live section. This also avoids a second per-voxel hash table lookup.
     */
    public static int encodeNative(ByteBuffer serialized, ByteBuffer out, LongToIntFunction classify)
    {
        ByteBuffer source = serialized.slice().order(serialized.order());
        int indices = SIZE * Short.BYTES;
        if (source.remaining() < 2 * Long.BYTES + indices) throw new IllegalArgumentException("Truncated Voxy section");
        int level = (int) (source.getLong() >>> 60);
        long metadata = source.getLong();
        int count = (int) metadata & 0xffff;
        if (level > 4 || count == 0 || count > SIZE || source.remaining() != indices + count * Long.BYTES)
            throw new IllegalArgumentException("Invalid Voxy section layout");

        Encoder encoder = ENCODER.get();
        encoder.distinct = count;
        source.asShortBuffer().get(encoder.ids);
        source.position(source.position() + indices);
        source.asLongBuffer().get(encoder.values, 0, count);
        for (short id : encoder.ids)
        {
            if (id < 0 || id >= count) throw new IllegalArgumentException("Invalid Voxy palette reference");
        }
        for (int id = 0; id < count; id++) encoder.classify(id, classify);
        return writeFrame(encoder, out, level > 0, (byte) (metadata >>> 16));
    }

    private static int writeFrame(Encoder encoder, ByteBuffer out, boolean parent, byte children)
    {
        if (out.remaining() < HEADER + RAW_BYTES + CHECKSUM + (parent ? 1 : 0))
        {
            throw new IllegalArgumentException("Expected a 32³ section and space for its raw frame");
        }
        // A parent sample represents multiple blocks. Its neighbours cannot prove it is hidden.
        if (!parent) encoder.mergeInteriors();
        ByteBuffer frame = out.slice();
        frame.putInt(parent ? PARENT_MAGIC : MAGIC).putShort((short) 0);
        encoder.write(frame);
        if (parent) frame.put(children);
        int length = frame.position();
        frame.putInt(checksum(frame, length));
        out.position(out.position() + frame.position());
        return frame.position();
    }

    private static int checksum(ByteBuffer frame, int length)
    {
        CRC32C crc = new CRC32C();
        crc.update(frame.slice(0, length));
        return (int) crc.getValue();
    }

    private static final class Encoder
    {
        // One-based hash slots distinguish ID zero from an unused slot. All actual IDs fit in 15 bits.
        private final short[] slots = new short[SIZE * 2];
        private final long[] values = new long[SIZE];
        private final byte[] kinds = new byte[SIZE];
        private final short[] ids = new short[SIZE];
        private final int[] counts = new int[SIZE];
        private int distinct;

        private int intern(long value, LongToIntFunction classify)
        {
            long mixed = (value ^ (value >>> 33)) * 0xff51afd7ed558ccdL;
            int slot = (int) (mixed >>> 48);
            while (this.slots[slot] != 0)
            {
                int id = Short.toUnsignedInt(this.slots[slot]) - 1;
                if (this.values[id] == value) return id;
                slot = (slot + 1) & (this.slots.length - 1);
            }
            int id = this.distinct++;
            this.values[id] = value;
            this.classify(id, classify);
            this.slots[slot] = (short) (id + 1);
            return id;
        }

        private void classify(int id, LongToIntFunction classify)
        {
            int kind = classify.applyAsInt(this.values[id]);
            if (kind < OTHER || kind > ROCK) throw new IllegalArgumentException("Unknown voxel classification");
            this.kinds[id] = (byte) kind;
            this.counts[id] = 0;
        }

        private void mergeInteriors()
        {
            for (int part = 0; part < 8; part++)
            {
                int base = CHUNK_EDGE * ((part & 1) + ((part >> 1) & 1) * EDGE + (part >> 2) * PLANE);
                int representative = -1;
                int most = 0;
                for (int y = 0; y < CHUNK_EDGE; y++)
                for (int z = 0; z < CHUNK_EDGE; z++)
                for (int x = 0; x < CHUNK_EDGE; x++)
                {
                    int id = this.ids[base + y * PLANE + z * EDGE + x];
                    if (this.kinds[id] == ROCK)
                    {
                        // Tag the counter by subchunk, avoiding a palette clear for each 16³ update unit.
                        int old = this.counts[id];
                        int count = (old >>> 16) == part ? (old & 0xffff) + 1 : 1;
                        this.counts[id] = (part << 16) | count;
                        if (count > most)
                        {
                            most = count;
                            representative = id;
                        }
                    }
                }
                if (representative >= 0) this.mergeInterior(base, (short) representative);
            }
        }

        private void mergeInterior(int base, short representative)
        {
            // Never depend on another independently replaceable Minecraft section for occlusion.
            for (int y = 1; y < CHUNK_EDGE - 1; y++)
            for (int z = 1; z < CHUNK_EDGE - 1; z++)
            for (int x = 1; x < CHUNK_EDGE - 1; x++)
            {
                int i = base + y * PLANE + z * EDGE + x;
                if (this.ids[i] != representative && this.isRock(i) &&
                        ((this.values[this.ids[i]] ^ this.values[representative]) & ~BLOCK_MASK) == 0 &&
                        this.isRock(i - 1) && this.isRock(i + 1) &&
                        this.isRock(i - EDGE) && this.isRock(i + EDGE) &&
                        this.isRock(i - PLANE) && this.isRock(i + PLANE))
                {
                    this.ids[i] = representative;
                }
            }
        }

        private boolean isRock(int i)
        {
            return this.kinds[this.ids[i]] == ROCK;
        }

        private void write(ByteBuffer frame)
        {
            // Reuse the counters for remapping and the hash table for (ID, span) pairs. Only
            // span starts need palette entries. Final ID width depends on the number of such entries.
            Arrays.fill(this.counts, 0, this.distinct, -1);
            short[] spans = this.slots;
            int end = 0;
            int used = 0;
            for (int column = 0; column < PLANE; column++)
            for (int y = 0; y < EDGE; )
            {
                int i = column + y * PLANE;
                int id = this.ids[i];
                if (this.counts[id] < 0)
                {
                    // No span costs more than its literal IDs. Keep this bound below a raw frame.
                    if ((used + 1) * Long.BYTES + SIZE * Short.BYTES > RAW_BYTES)
                    {
                        frame.position(HEADER); // Palette count remains zero for raw data.
                        for (short raw : this.ids) frame.putLong(this.values[raw]);
                        return;
                    }
                    this.counts[id] = used++;
                    frame.putLong(this.values[id]);
                }
                int length = 1;
                while (y + length < EDGE && this.ids[i + length * PLANE] == id) length++;
                int slope = 0;
                if (length == 1 && this.kinds[id] == WATER && y + 2 < EDGE)
                {
                    // The upper byte is packed light. Only encode a slope if every full 64-bit
                    // state matches exactly, so a biome change or underwater feature splits the span.
                    long first = this.values[id];
                    long step = this.values[this.ids[i + PLANE]] - first;
                    if ((step << Byte.SIZE) == 0)
                    {
                        while (y + length < EDGE)
                        {
                            int next = this.ids[i + length * PLANE];
                            if (this.kinds[next] != WATER || this.values[next] != first + step * length) break;
                            length++;
                        }
                        if (length >= 3) slope = (byte) (step >>> LIGHT_SHIFT);
                        else length = 1;
                    }
                }
                if (used == 1 && slope != 0)
                {
                    // A one-entry palette denotes a uniform section. Make the first gradient's
                    // endpoint explicit, or emit a literal if that would leave too short a span.
                    if (length > 3 && this.ids[i + (length - 1) * PLANE] != id) length--;
                    else
                    {
                        length = 1;
                        slope = 0;
                    }
                }
                spans[end++] = (short) this.counts[id];
                spans[end++] = (short) (length | (slope << Byte.SIZE));
                y += length;
            }
            frame.putShort(Integer.BYTES, (short) used);
            if (used == 1) return;
            boolean narrow = used <= 128;
            for (int index = 0; index < end; index += 2)
            {
                int code = spans[index];
                int length = spans[index + 1] & 0xff;
                int slope = spans[index + 1] >> Byte.SIZE;
                if (length > 1) code |= narrow ? 0x80 : 0x8000;
                if (narrow) frame.put((byte) code);
                else frame.putShort((short) code);
                if (length > 1) frame.put((byte) (length | (slope == 0 ? 0 : GRADIENT)));
                if (slope != 0) frame.put((byte) slope);
            }
        }
    }

    /** Expects exactly one frame in the remaining bytes. A failed read never consumes input. */
    public static void decode(ByteBuffer in, long[] target)
    {
        decode(in, target, false);
    }

    /** The child mask is independent of the downsampled voxel states. */
    public static byte decodeParent(ByteBuffer in, long[] target)
    {
        return decode(in, target, true);
    }

    private static byte decode(ByteBuffer in, long[] target, boolean parent)
    {
        ByteBuffer frame = in.slice();
        int crcOffset = frame.remaining() - CHECKSUM;
        int length = crcOffset - (parent ? 1 : 0);
        if (target.length != SIZE || length < HEADER + Long.BYTES || length > HEADER + RAW_BYTES ||
                frame.getInt() != (parent ? PARENT_MAGIC : MAGIC) || frame.getInt(crcOffset) != checksum(frame, crcOffset))
        {
            throw new IllegalArgumentException("Invalid section header, size or CRC32C");
        }
        byte children = parent ? frame.get(length) : 0;
        frame.limit(length);
        int used = Short.toUnsignedInt(frame.getShort());
        if (used == 0)
        {
            if (frame.remaining() != RAW_BYTES) throw new IllegalArgumentException("Invalid raw section size");
            frame.asLongBuffer().get(target);
        }
        else
        {
            if (used > SIZE || frame.remaining() < used * Long.BYTES)
            {
                throw new IllegalArgumentException("Invalid section palette size");
            }
            frame.position(HEADER + used * Long.BYTES);
            if (used == 1) Arrays.fill(target, frame.getLong(HEADER));
            else readColumns(frame, target, used);
            if (frame.hasRemaining()) throw new IllegalArgumentException("Trailing section data");
        }
        in.position(in.limit());
        return children;
    }

    private static void readColumns(ByteBuffer frame, long[] target, int used)
    {
        boolean narrow = used <= 128;
        for (int column = 0; column < PLANE; column++)
        for (int y = 0; y < EDGE; )
        {
            if (frame.remaining() < (narrow ? 1 : 2)) throw new IllegalArgumentException("Truncated section");
            int code = narrow ? frame.get() : frame.getShort();
            int id = code & (narrow ? 0x7f : 0x7fff);
            if (id >= used) throw new IllegalArgumentException("Invalid section palette reference");
            long value = frame.getLong(HEADER + id * Long.BYTES);
            int count = 1;
            long step = 0;
            if (code < 0)
            {
                if (!frame.hasRemaining()) throw new IllegalArgumentException("Missing span length");
                int token = Byte.toUnsignedInt(frame.get());
                count = token & ~GRADIENT;
                if (count < 2 || count > EDGE - y) throw new IllegalArgumentException("Invalid column span");
                if ((token & GRADIENT) != 0)
                {
                    if (count < 3 || !frame.hasRemaining()) throw new IllegalArgumentException("Invalid light span");
                    step = (long) frame.get() << LIGHT_SHIFT;
                    if (step == 0) throw new IllegalArgumentException("Invalid light slope");
                }
            }
            for (int end = y + count; y < end; y++)
            {
                target[column + y * PLANE] = value;
                value += step;
            }
        }
    }
}
//#endif
