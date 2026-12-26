import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Random;
import java.util.function.LongToIntFunction;
import java.util.stream.IntStream;
import java.util.zip.CRC32C;

import static io.github.halfmasa.xaerobinding.feature.voxy.VoxySectionCodec.*;

/** Standalone JDK test. Compile alongside VoxySectionCodec.java, then run VoxySectionCodecTest. */
public final class VoxySectionCodecTest
{
    private static final int SIZE = 32 * 32 * 32;
    private static final int MAX_FRAME = SIZE * 8 + 10;
    private static final long STONE = 1L << 27;
    private static final long GRANITE = 2L << 27;
    private static final long SOURCE = 3L << 27;
    private static final long KELP = 4L << 27;
    private static final long BIOME = 1L << 47;
    private static final long LIGHT = 1L << 56;
    private static final LongToIntFunction CLASSIFY = state -> switch ((int) (state >>> 27) & 0xfffff)
    {
        case 1, 2 -> ROCK;
        case 3 -> WATER;
        default -> OTHER;
    };

    private static void check(boolean condition, String message)
    {
        if (!condition) throw new AssertionError(message);
    }

    private static void reject(Runnable task)
    {
        try
        {
            task.run();
        }
        catch (IllegalArgumentException expected)
        {
            return;
        }
        throw new AssertionError("Accepted invalid data");
    }

    private static byte[] roundTrip(long[] voxels, long[] expected, LongToIntFunction classifier)
    {
        // Include an unaligned surrounding envelope and non-default byte order.
        ByteBuffer out = ByteBuffer.allocateDirect(MAX_FRAME + 13).order(ByteOrder.LITTLE_ENDIAN);
        out.position(13);
        int length = encode(voxels.clone(), out, classifier);
        check(length <= MAX_FRAME && out.position() == length + 13, "Bad frame size");
        ByteBuffer frame = out.flip().position(13).asReadOnlyBuffer().order(ByteOrder.LITTLE_ENDIAN);
        long[] target = new long[SIZE];
        Arrays.fill(target, -1);
        decode(frame, target);
        check(!frame.hasRemaining(), "Did not consume exactly one frame");
        check(Arrays.equals(expected, target), "Mismatch at " + Arrays.mismatch(expected, target));
        byte[] bytes = new byte[length];
        out.get(bytes);
        return bytes;
    }

    private static void water()
    {
        long[] section = new long[SIZE];
        check(roundTrip(section, section, CLASSIFY).length == 18, "Uniform air");
        Arrays.fill(section, SOURCE);
        check(roundTrip(section, section, CLASSIFY).length == 18, "Uniform water");
        for (int i = 0; i < SIZE; i++)
        {
            int y = i >>> 10;
            section[i] = y == 0 ? STONE : y == 10 ? KELP : y < 20 ? SOURCE : SOURCE | BIOME | (31 - y) * LIGHT;
        }
        HashSet<Long> classified = new HashSet<>();
        byte[] encoded = roundTrip(section, section, value -> {
            check(classified.add(value), "Classified identical voxel twice");
            return CLASSIFY.applyAsInt(value);
        });
        // Each column has a bed, two static spans separated by kelp, and a descending light gradient.
        check(classified.size() == 15 && ByteBuffer.wrap(encoded).getShort(4) == 4, "Unused light entries");
        check(encoded.length == 10 + 8 * 4 + 1024 * (1 + 2 + 1 + 2 + 3), "Unexpected span count");
        System.out.println("Two water layers + kelp + light gradient, before Zstd: " + encoded.length + " bytes");
        section[2] = SOURCE | BIOME | (5 * LIGHT);
        check(ByteBuffer.wrap(roundTrip(section, section, CLASSIFY)).getShort(4) == 5, "Missing literal light");
        section[12 * 1024] = 0;
        section[13 * 1024] = KELP;
        section[14 * 1024] = SOURCE | 0xffL * LIGHT;
        section[15 * 1024] = SOURCE | 0x1ffL * BIOME;
        section[31 * 1024] = Long.MAX_VALUE;
        roundTrip(section, section, CLASSIFY);
        // A gradient-only section must not be mistaken for uniform water.
        for (int i = 0; i < SIZE; i++) section[i] = SOURCE | ((i >>> 10) * LIGHT);
        encoded = roundTrip(section, section, CLASSIFY);
        check(ByteBuffer.wrap(encoded).getShort(4) == 2, "Gradient-only palette");
        for (int i = 0; i < SIZE; i++) section[i] = SOURCE | (Math.min(i >>> 10, 2) * LIGHT);
        roundTrip(section, section, CLASSIFY);
        for (int i = 0; i < SIZE; i++) section[i] = SOURCE | (Math.min(i >>> 10, 4) * 64 * LIGHT);
        roundTrip(section, section, CLASSIFY);
    }

    private static void rock()
    {
        long[] section = new long[SIZE];
        Arrays.fill(section, STONE);
        for (int i = 0; i < SIZE; i++)
        {
            int x = i & 15, z = (i >>> 5) & 15, y = (i >>> 10) & 15;
            if (x == 0 || x == 15 || y == 0 || y == 15 || z == 0 || z == 15) section[i] = GRANITE;
        }
        int center = 8 + 8 * 32 + 8 * 1024;
        section[center] = GRANITE;
        section[center + 1] = GRANITE | BIOME;
        section[center + 2] = GRANITE | LIGHT;
        section[center + 3] = GRANITE | 1;
        long[] expected = section.clone();
        expected[center] = STONE;
        roundTrip(section, expected, CLASSIFY);
        for (int offset : new int[] {-1, 1, -32, 32, -1024, 1024})
        {
            long before = section[center + offset];
            section[center + offset] = offset < 0 ? SOURCE : 0;
            roundTrip(section, section, CLASSIFY);
            section[center + offset] = before;
        }
        // Each subchunk has a different dominant material and must be independently replaceable.
        for (int i = 0; i < SIZE; i++) section[i] = (i & 16) == 0 ? STONE : GRANITE;
        expected = section.clone();
        section[center] = GRANITE;
        section[center + 16] = STONE;
        roundTrip(section, expected, CLASSIFY);
    }

    private static void randomized(int seed)
    {
        Random random = new Random(seed);
        long[] section = new long[SIZE];
        long[] palette = new long[1 + random.nextInt(300)];
        for (int i = 0; i < palette.length; i++) palette[i] = random.nextLong();
        for (int i = 0; i < SIZE; i++)
        {
            section[i] = switch (random.nextInt(7))
            {
                case 0 -> SOURCE | random.nextLong(256) * LIGHT | random.nextLong(512) * BIOME;
                case 1 -> random.nextLong();
                default -> i >= 1024 && random.nextBoolean() ? section[i - 1024] : palette[random.nextInt(palette.length)];
            };
        }
        roundTrip(section, section, v -> CLASSIFY.applyAsInt(v) == WATER ? WATER : OTHER);
        fromNative(section, section, 1 + seed % 4, random.nextInt(256));
    }

    // Voxy 0.2.20-beta SaveLoadSystem3 stores 16-bit indices followed by a 64-bit palette.
    // Leave an unaligned prefix so the codec must respect the caller's position and byte order.
    private static ByteBuffer nativeSection(long[] section, int level, int mask, ByteOrder order)
    {
        ByteBuffer bytes = ByteBuffer.allocate(5 + 16 + SIZE * 10).order(order);
        var palette = new LinkedHashMap<Long, Integer>();
        bytes.position(5).putLong((long) level << 60 | 0x0fef_fdec_eeff_fff0L);
        int metadata = bytes.position();
        bytes.putLong(0);
        for (long sample : section)
        {
            int id = palette.computeIfAbsent(sample, ignored -> palette.size());
            bytes.putShort((short) id);
        }
        bytes.putLong(metadata, (long) mask << 16 | palette.size());
        for (long sample : palette.keySet()) bytes.putLong(sample);
        return bytes.flip().position(5);
    }

    private static byte[] fromNative(long[] section, long[] expected, int level, int mask)
    {
        ByteOrder order = (level & 1) == 0 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN;
        ByteBuffer source = nativeSection(section, level, mask, order);
        ByteBuffer input = source.asReadOnlyBuffer().order(order);
        ByteBuffer out = ByteBuffer.allocateDirect(8 + MAX_FRAME + 1).order(order);
        out.putLong(~source.getLong(5));
        int size = encodeNative(input, out, CLASSIFY);
        check(input.equals(source) && input.position() == 5, "Consumed native fallback candidate");
        check(out.position() == 8 + size && out.getLong(0) == ~source.getLong(5), "Overwrote storage header");
        byte[] encoded = new byte[size];
        out.flip().position(8).get(encoded);
        ByteBuffer frame = out.position(8).asReadOnlyBuffer().order(order);
        long[] target = new long[SIZE];
        if (level == 0) decode(frame, target);
        else check(Byte.toUnsignedInt(decodeParent(frame, target)) == mask, "Lost L" + level + " children");
        check(!frame.hasRemaining() && Arrays.equals(target, expected), "Voxel mismatch at L" + level);
        return encoded;
    }

    private static void nativeCompatibility()
    {
        long[] section = new long[SIZE];
        Arrays.fill(section, STONE);
        int center = 8 * 1024 + 8 * 32 + 8;
        section[center] = GRANITE;
        long[] merged = section.clone();
        merged[center] = STONE;
        // The same fully enclosed material may be merged at L0 but never in a parent LOD.
        byte[] old = roundTrip(section, merged, CLASSIFY);
        check(Arrays.equals(old, fromNative(section, merged, 0, 255)), "Incompatible L0 frame");
        reject(() -> decodeParent(ByteBuffer.wrap(old), merged));
        for (int level = 1; level <= 4; level++)
        {
            for (int mask : new int[] {0, 1, 0x80, 0xa5, 255}) fromNative(section, section, level, mask);
        }
        byte[] parent = fromNative(section, section, 4, 0x5a);
        reject(() -> decode(ByteBuffer.wrap(parent), merged));
        parent[parent.length - 5] ^= 1; // Non-empty child mask is covered by CRC32C.
        ByteBuffer corrupt = ByteBuffer.wrap(parent);
        reject(() -> decodeParent(corrupt, merged));
        check(corrupt.position() == 0, "Consumed bad parent frame");

        // Exercise every child bit pattern on uniform (air with sky light) data.
        Arrays.fill(section, 15 * LIGHT);
        ByteBuffer source = nativeSection(section, 1, 0, ByteOrder.LITTLE_ENDIAN);
        ByteBuffer out = ByteBuffer.allocate(MAX_FRAME + 1);
        for (int mask = 0; mask < 256; mask++)
        {
            source.putLong(13, (long) mask << 16 | 1);
            check(encodeNative(source, out.clear(), CLASSIFY) == 19, "Unexpected uniform L1 frame");
            check(Byte.toUnsignedInt(decodeParent(out.flip(), merged)) == mask &&
                    Arrays.equals(section, merged), "Uniform section lost metadata");
        }

        // Malformed native input must be rejected before palette lookup.
        source.putLong(5, 5L << 60);
        reject(() -> encodeNative(source, out.clear(), CLASSIFY));
        source.putLong(5, 2L << 60);
        source.putLong(13, 0);
        reject(() -> encodeNative(source, out.clear(), CLASSIFY));
        source.putLong(13, 1);
        source.putShort(21, (short) 1);
        reject(() -> encodeNative(source, out.clear(), CLASSIFY));
        source.putShort(21, (short) 0);
        reject(() -> encodeNative(source, ByteBuffer.allocate(MAX_FRAME), CLASSIFY));
        reject(() -> encodeNative(source.limit(source.limit() - 1), out.clear(), CLASSIFY));
        reject(() -> encodeNative(source.limit(11), out.clear(), CLASSIFY));
        for (int i = 0; i < SIZE; i++) section[i] = i * 0x9e3779b97f4a7c15L;
        check(fromNative(section, section, 4, 0x55).length == MAX_FRAME + 1, "Parent raw frame");
    }

    private static void limits()
    {
        long[] section = new long[SIZE];
        for (int size : new int[] {2, 127, 128, 129, 255, 256, 24576, 24577, SIZE})
        {
            for (int i = 0; i < SIZE; i++) section[i] = (i % size) * 0x9e3779b97f4a7c15L;
            byte[] encoded = roundTrip(section, section, v -> OTHER);
            if (size == SIZE) check(encoded.length == MAX_FRAME, "Expected raw fallback");
        }
        section[0] = Long.MIN_VALUE;
        section[1] = Long.MAX_VALUE;
        roundTrip(section, section, v -> OTHER);
        reject(() -> encode(new long[SIZE - 1], ByteBuffer.allocate(MAX_FRAME), CLASSIFY));
        reject(() -> encode(section, ByteBuffer.allocate(MAX_FRAME - 1), CLASSIFY));
        reject(() -> encode(section, ByteBuffer.allocate(MAX_FRAME), v -> 3));
    }

    private static void malformed(byte[] bytes, boolean fixCrc)
    {
        ByteBuffer input = ByteBuffer.wrap(bytes);
        if (fixCrc)
        {
            CRC32C crc = new CRC32C();
            crc.update(bytes, 0, bytes.length - 4);
            input.putInt(bytes.length - 4, (int) crc.getValue());
        }
        reject(() -> decode(input, new long[SIZE]));
        check(input.position() == 0, "Consumed malformed frame");
    }

    private static void corruption()
    {
        long[] section = new long[SIZE];
        Arrays.fill(section, 0, SIZE / 2, SOURCE);
        byte[] good = roundTrip(section, section, CLASSIFY);
        reject(() -> decode(ByteBuffer.wrap(good), new long[SIZE + 1]));
        for (int length : new int[] {0, 3, 9, 17, 18, good.length - 1, good.length + 1})
        {
            malformed(Arrays.copyOf(good, length), length >= 9);
        }
        for (int i : new int[] {0, 4, 6, 22, good.length - 1})
        {
            byte[] changed = good.clone();
            changed[i] ^= 1;
            malformed(changed, false);
        }
        // Keep the CRC correct to exercise structural checks separately.
        for (int[] change : new int[][] {{0, 0}, {4, 255}, {5, 0}, {22, 3}, {23, 0}, {23, 33}, {23, 130}, {25, 17}})
        {
            byte[] changed = good.clone();
            changed[change[0]] = (byte) change[1];
            malformed(changed, true);
        }
    }

    public static void main(String[] args)
    {
        water();
        rock();
        limits();
        corruption();
        nativeCompatibility();
        IntStream.range(0, 128).parallel().forEach(VoxySectionCodecTest::randomized);
        System.out.println("VoxySectionCodec OK: L0-L4, all child masks, water, rock, limits, corruption, " +
                "128 parallel randomized L0 + parent pairs");
    }
}
