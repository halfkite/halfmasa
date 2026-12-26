package io.github.halfmasa.xaerobinding.feature.voxy.predict;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.XaeroWorldBinding;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipException;

import static io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionArea.*;

/** Separate surface samples, never a Voxy database. Each completed region is an atomic checkpoint. */
public record PredictionStore(Path directory, int step)
{
    private static final int MAGIC = 0x48504d01;
    // Bound lock storage even for very large areas. Only competing writes to
    // the same stripe serialize, including writes from a previous session.
    private static final Object[] WRITE_LOCKS = java.util.stream.IntStream.range(0, 64)
            .mapToObj(i -> new Object()).toArray();
    private static final String SELECTED = "active";

    public static String hash(String text)
    {
        return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8)).toString();
    }

    public static PredictionStore select(Path dimension, long seed, int step) throws IOException
    {
        String key = hash(Long.toString(seed)) + "-" + step;
        Path path = dimension.resolve(key);
        Files.createDirectories(path);
        publish(dimension.resolve(SELECTED), out -> out.writeUTF(key));
        return new PredictionStore(path, step);
    }

    public static PredictionStore active(Path dimension) throws IOException
    {
        Path pointer = dimension.resolve(SELECTED);
        if (Files.notExists(pointer)) return null;
        try (DataInputStream in = new DataInputStream(Files.newInputStream(pointer)))
        {
            String key = in.readUTF();
            if (!key.matches("[0-9a-f-]{36}-[248]")) throw new IOException("Invalid prediction cache identifier");
            return new PredictionStore(dimension.resolve(key), key.charAt(key.length() - 1) - '0');
        }
    }

    private Path file(Region r) { return directory.resolve("r." + r.x() + "." + r.z() + ".hmp"); }

    private interface Writer { void write(DataOutputStream out) throws IOException; }

    private static void publish(Path path, Writer writer) throws IOException
    {
        Path tmp = Files.createTempFile(path.getParent(), ".prediction-", ".part");
        try
        {
            try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp))))
            {
                writer.write(out);
            }
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        }
        finally
        {
            Files.deleteIfExists(tmp);
        }
    }

    public void write(Region region, long[][] chunks) throws IOException
    {
        // A stopped worker may still be saving while the next task fills the same
        // region. Merge under a shared lock, including across separate store objects.
        synchronized (WRITE_LOCKS[Math.floorMod(file(region).hashCode(), WRITE_LOCKS.length)])
        {
            long[][] existing = readForGeneration(region);
            if (existing != null)
                for (int i = 0; i < COUNT; i++)
                    if (chunks[i] == null) chunks[i] = existing[i];
            publish(file(region), raw -> writeColumns(raw, region, chunks));
        }
    }

    private void writeColumns(DataOutputStream raw, Region region, long[][] chunks) throws IOException
    {
        try (var out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(raw))))
        {
            out.writeInt(MAGIC);
            out.writeInt(region.x());
            out.writeInt(region.z());
            out.writeByte(step);
            for (long[] chunk : chunks)
            {
                out.writeBoolean(chunk != null);
                if (chunk != null) for (long value : chunk) out.writeLong(value);
            }
        }
    }

    public long[][] read(Region region) throws IOException
    {
        Path source = file(region);
        if (Files.notExists(source)) return null;
        try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(
                new BufferedInputStream(Files.newInputStream(source))))))
        {
            if (in.readInt() != MAGIC || in.readInt() != region.x() || in.readInt() != region.z()
                    || in.readUnsignedByte() != step) throw new ZipException("Invalid prediction region header");
            long[][] chunks = new long[COUNT][];
            for (int i = 0; i < COUNT; i++)
            {
                if (!in.readBoolean()) continue;
                long[] samples = new long[(16 / step) * (16 / step)];
                for (int k = 0; k < samples.length; k++)
                {
                    long column = in.readLong();
                    if (!PredictionSampler.valid(column)) throw new ZipException("Invalid prediction column");
                    samples[k] = column;
                }
                chunks[i] = samples;
            }
            if (in.read() != -1) throw new ZipException("Trailing prediction data");
            return chunks;
        }
    }

    public long[][] readForGeneration(Region region) throws IOException
    {
        try { return read(region); }
        catch (ZipException | EOFException e)
        {
            XaeroWorldBinding.LOGGER.warn("Rebuilding damaged prediction region {}", region, e);
            return null;
        }
    }
}
//#endif
