package io.github.halfmasa.xaerobinding.feature.voxy;

//#if MC == 26.3
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.UUID;
import java.util.regex.Pattern;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;
import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static java.nio.file.StandardOpenOption.WRITE;

/** Select the root before Voxy reads config.json or opens any dimension. */
public final class VoxyPaths
{
    static final String COMPACT_DATABASE = "halfmasa-v1";
    private static final String WORLD_ID = "config/halfmasa/voxy-world-id";
    private static final Pattern UUID_FORMAT = Pattern.compile("[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}");

    private VoxyPaths() {}

    // Surface records use the compact codec, but their underground detail cannot be recovered.
    // Keep each format's address and marker tied together through scan, copy and publication.
    enum Format
    {
        NATIVE(null, null),
        COMPACT("compact-v1", "halfmasa-compact-v2"),
        SURFACE("surface-v1", "halfmasa-surface-v1");

        final String folder, managedName, marker, version;

        Format(String folder, String version)
        {
            this.folder = folder;
            this.managedName = folder == null ? null : "halfmasa-" + folder;
            this.marker = folder == null ? null : "." + this.managedName;
            this.version = version;
        }

        Path local(Path world) { return world.resolve(this == NATIVE ? "voxy" : "voxy-" + managedName); }
        Path outside(Path base, String id) { return (this == NATIVE ? base : base.resolve(folder)).resolve(id); }

        String recognizedFormat(Path root) throws IOException
        {
            String value = readMetadata(root.resolve(marker));
            if (version.equals(value)) return value;
            return this == COMPACT && managedName.equals(value) ? value : null; // Legacy L0-only cache.
        }

        boolean matches(Path resolved)
        {
            if (this == NATIVE || resolved == null || resolved.getParent() == null) return false;
            Path parent = resolved.getParent();
            String name = resolved.getFileName().toString();
            boolean local = name.equals("voxy-" + managedName) && !parent.endsWith(".voxy/saves");
            boolean managed = (parent.endsWith(".voxy/" + managedName)
                    || parent.endsWith(".voxy/saves/singleplayer/" + folder)) && UUID_FORMAT.matcher(name).matches();
            return (local || managed) && Files.isRegularFile(resolved.resolve(marker), NOFOLLOW_LINKS);
        }
    }

    public static Path resolve(Path original, Path gameDir, Path worldRoot, boolean external, boolean compact)
            throws IOException
    {
        return resolve(original, gameDir, worldRoot, external, compact, false);
    }

    public static Path resolve(Path original, Path gameDir, Path worldRoot, boolean external, boolean compact,
                               boolean surface) throws IOException
    {
        Format format = !compact ? Format.NATIVE : surface ? Format.SURFACE : Format.COMPACT;
        Path game = gameDir.toAbsolutePath().normalize();
        if (worldRoot == null)
        {
            if (!compact) return original;
            Path server = original.toAbsolutePath();
            // Only accept Voxy's own direct server entries. Never use the address as a path component.
            if (!game.resolve(".voxy/saves").equals(server.getParent()) || !server.equals(server.normalize()))
                return original;
            String name = server.getFileName().toString();
            if ("realms".equalsIgnoreCase(name) || "UNKNOWN".equalsIgnoreCase(name)) return original;
            String key = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)).toString();
            return compactRoot(directory(game, ".voxy", format.managedName).resolve(key), format);
        }

        Path world = worldRoot.toAbsolutePath().normalize();
        Path local = world.resolve("voxy");
        if (!local.equals(original.toAbsolutePath().normalize())) return original;
        if (!external) return compact ? compactRoot(format.local(world), format) : original;
        Path base = externalBase(game);
        try (var registry = registry(base))
        {
            String id = worldId(world, base);
            if (id == null) id = UUID.randomUUID().toString();
            bind(world, base, id);
            if (compact) directory(base, format.folder);
            Path selected = format.outside(base, id);
            if (!Files.notExists(selected, NOFOLLOW_LINKS)) requireDirectory(selected);
            return compact ? compactRoot(selected, format) : selected;
        }
    }

    public static boolean isCompact(Path resolved)
    {
        return Format.COMPACT.matches(resolved) || isSurface(resolved);
    }

    public static boolean isSurface(Path resolved)
    {
        return Format.SURFACE.matches(resolved);
    }

    static Path externalBase(Path game) { return game.resolve(".voxy/saves/singleplayer"); }

    static FileChannel registry(Path base) throws IOException
    {
        ensureDirectory(base.resolve(".owners"));
        return lock(base.resolve(".owners/registry.lock"), true);
    }

    private static Path compactRoot(Path root, Format format) throws IOException
    {
        Path marker = root.resolve(format.marker);
        if (Files.notExists(root, NOFOLLOW_LINKS))
        {
            Files.createDirectory(root);
            Files.writeString(marker, format.version, CREATE_NEW);
        }
        else
        {
            requireDirectory(root);
            // Leave the existing directory and marker names stable. Older builds must
            // refuse this store before any higher-LOD compact frame can be written.
            String version = format.recognizedFormat(root);
            Format other = format == Format.SURFACE ? Format.COMPACT : Format.SURFACE;
            if (version == null || !Files.notExists(root.resolve(other.marker), NOFOLLOW_LINKS))
                throw new IOException("Unrecognized or mixed Voxy compact store: " + root);
            if (!format.version.equals(version)) writeMetadata(marker, format.version);
        }
        return root;
    }

    // A copied save also carries its UUID. Fork it while the previous owner exists, but
    // keep the same cache after a folder rename. The owner index stays outside the save.
    static String worldId(Path world, Path base) throws IOException
    {
        Path marker = world.resolve(WORLD_ID);
        if (checkDirectory(marker.getParent()) && !Files.notExists(marker, NOFOLLOW_LINKS))
        {
            String id = readMetadata(marker).strip();
            if (!UUID_FORMAT.matcher(id).matches())
                throw new IOException("Invalid Voxy world identifier in " + marker);
            Path owner = base.resolve(".owners").resolve(id);
            if (checkDirectory(owner.getParent()) && !Files.notExists(owner, NOFOLLOW_LINKS))
            {
                Path previous;
                try { previous = Path.of(readMetadata(owner)); }
                catch (InvalidPathException error) { throw new IOException("Invalid Voxy owner: " + owner, error); }
                if (!previous.isAbsolute()) throw new IOException("Relative Voxy owner: " + owner);
                if (previous.equals(world) || (Files.exists(previous) && Files.isSameFile(previous, world))) return id;
                if (Files.notExists(previous, NOFOLLOW_LINKS)) return id;
            }
        }
        return null;
    }

    static void bind(Path world, Path base, String id) throws IOException
    {
        Path marker = world.resolve(WORLD_ID);
        Path owner = base.resolve(".owners").resolve(id);
        ensureDirectory(marker.getParent());
        if (Files.notExists(owner, NOFOLLOW_LINKS) || !readMetadata(owner).equals(world.toString()))
            writeMetadata(owner, world.toString());
        if (Files.notExists(marker, NOFOLLOW_LINKS) || !readMetadata(marker).strip().equals(id))
            writeMetadata(marker, id);
    }

    static String readMetadata(Path path) throws IOException
    {
        if (!Files.isRegularFile(path, NOFOLLOW_LINKS) || Files.size(path) > 128 * 1024)
            throw new IOException("Invalid Voxy metadata file: " + path);
        return Files.readString(path);
    }

    private static void writeMetadata(Path path, String value) throws IOException
    {
        Path temp = Files.createTempFile(path.getParent(), "voxy-", ".tmp");
        try
        {
            Files.writeString(temp, value);
            Files.move(temp, path, ATOMIC_MOVE, REPLACE_EXISTING);
        }
        finally
        {
            Files.deleteIfExists(temp);
        }
    }

    private static Path directory(Path root, String... components) throws IOException
    {
        for (String component : components)
        {
            root = root.resolve(component);
            if (Files.notExists(root, NOFOLLOW_LINKS)) Files.createDirectory(root);
            requireDirectory(root);
        }
        return root;
    }

    static void requireDirectory(Path path) throws IOException
    {
        var attrs = Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
        // On Windows a directory junction is both a directory and "other".
        if (!attrs.isDirectory() || attrs.isOther() || attrs.isSymbolicLink())
            throw new IOException("Unexpected Voxy directory or link: " + path);
    }

    static boolean checkDirectory(Path path) throws IOException
    {
        if (path.getParent() != null && !checkDirectory(path.getParent())) return false;
        if (Files.notExists(path, NOFOLLOW_LINKS)) return false;
        requireDirectory(path);
        return true;
    }

    static void ensureDirectory(Path path) throws IOException
    {
        if (path.getParent() != null) ensureDirectory(path.getParent());
        if (Files.notExists(path, NOFOLLOW_LINKS)) Files.createDirectory(path);
        requireDirectory(path);
    }

    static FileChannel lock(Path path, boolean create) throws IOException
    {
        var channel = create ? FileChannel.open(path, CREATE, WRITE, NOFOLLOW_LINKS)
                : FileChannel.open(path, WRITE, NOFOLLOW_LINKS);
        try
        {
            if (channel.tryLock() == null) throw new IOException("Voxy storage is in use: " + path);
            return channel;
        }
        catch (IOException | OverlappingFileLockException conflict)
        {
            channel.close();
            throw new IOException("Cannot lock Voxy storage: " + path, conflict);
        }
    }

}
//#endif
