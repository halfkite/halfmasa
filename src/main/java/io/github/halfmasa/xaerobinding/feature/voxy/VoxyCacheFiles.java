package io.github.halfmasa.xaerobinding.feature.voxy;

//#if MC == 26.3
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

import static io.github.halfmasa.xaerobinding.feature.voxy.VoxyPaths.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Explicit operations on a single world's caches. Neither scanning nor selecting a path moves data. */
public final class VoxyCacheFiles
{
    public enum Operation { COPY, DELETE }

    private static final Pattern DIMENSION = Pattern.compile("[0-9a-f]{32}");
    private static final Pattern DB_FILE = Pattern.compile(
            "CURRENT|IDENTITY|LOCK|LOG(?:\\.old\\.[0-9]+)?|(?:MANIFEST|OPTIONS)-[0-9]+|[0-9]+\\.(?:sst|log|ldb|blob|dbtmp)");

    private VoxyCacheFiles() {}

    private record Scope(Path world, Path base, Path active, String id, String binding, Identity identity)
    {
        Path root(boolean external, Format format)
        {
            return external ? format.outside(base, id) : format.local(world);
        }

        void verify() throws IOException
        {
            if (!identity.equals(worldIdentity(world))) throw new IOException("World changed: " + world);
            String now = worldId(world, base);
            if (!Objects.equals(now, binding) && !id.equals(now)) throw new IOException("World binding changed: " + world);
        }
    }

    /** Only scan can construct a selection. Never accept a destination supplied by a UI or saved JSON. */
    public static final class Entry
    {
        private final Scope scope;
        private final Format format;
        private final boolean external, exists, targetMissing;
        private final Manifest manifest;

        private Entry(Scope scope, boolean external, Format format) throws IOException
        {
            this.scope = scope;
            this.external = external;
            this.format = format;
            exists = !missing(path());
            targetMissing = missing(target());
            manifest = exists ? inspect(path(), format) : null;
        }

        public Path path() { return scope.root(external, format); }
        public Path target() { return scope.root(!external, format); }
        public boolean external() { return external; }
        public boolean compact() { return format != Format.NATIVE; }
        public boolean surface() { return format == Format.SURFACE; }
        public boolean active() { return scope.active.equals(path()); }
        public boolean exists() { return exists; }
        public boolean recognized() { return manifest != null; }
        public boolean canCopy() { return recognized() && targetMissing; }
        public boolean canDelete() { return recognized() && !active(); }
        public long bytes() { return !exists ? 0 : recognized() ? manifest.bytes : -1; }
    }

    public static List<Entry> scan(Path gameDir, Path worldRoot, Path activeBasePath) throws IOException
    {
        if (worldRoot == null || activeBasePath == null) throw new IOException("No active singleplayer Voxy cache");
        Path world = worldRoot.toAbsolutePath().normalize();
        Path base = externalBase(gameDir.toAbsolutePath().normalize());
        Identity identity = worldIdentity(world);
        String binding = worldId(world, base);
        String id = binding != null ? binding : UUID.randomUUID().toString();
        Scope scope = new Scope(world, base, activeBasePath.toAbsolutePath().normalize(), id, binding, identity);
        var entries = new ArrayList<Entry>();
        for (Format format : Format.values())
        {
            entries.add(new Entry(scope, false, format));
            entries.add(new Entry(scope, true, format));
        }
        if (entries.stream().noneMatch(Entry::active)) throw new IOException("Unrecognized active Voxy root: " + scope.active);
        return List.copyOf(entries);
    }

    /** Run on a worker only after the owning Voxy session has shut down. */
    public static void execute(Operation action, Entry entry, Path activeBasePath) throws IOException
    {
        if (entry == null || activeBasePath == null || !entry.scope.active.equals(activeBasePath.toAbsolutePath().normalize()))
            throw new IOException("Voxy session changed");
        boolean copy = action == Operation.COPY;
        if (action == null || !(copy ? entry.canCopy() : entry.canDelete()))
            throw new IOException("Unavailable Voxy cache action: " + entry.path());

        Scope scope = entry.scope;
        scope.verify();
        Path source = entry.path();
        Manifest current = inspect(source, entry.format);
        // The active DB may flush extra sections at shutdown. An idle cache must match
        // the exact inventory approved by the user, including file identities and times.
        if (current == null || !entry.manifest.sameStore(current)
                || (!entry.active() && !entry.manifest.files.equals(current.files)))
            throw new IOException("Voxy cache changed since confirmation: " + source);

        try (DatabaseLocks locks = new DatabaseLocks())
        {
            for (Path file : current.identities.keySet()) locks.acquire(source.resolve(file).resolveSibling("LOCK"));
            current.verify(source, entry.format);
            if (copy) copy(entry, current);
            else delete(entry, current, locks);
        }
    }

    private static void copy(Entry entry, Manifest source) throws IOException
    {
        Path target = entry.target();
        if (!missing(target)) throw new FileAlreadyExistsException(target.toString());
        ensureDirectory(target.getParent());
        Path staging = Files.createTempDirectory(target.getParent(), ".halfmasa-copy-");
        boolean published = false;
        try
        {
            for (var item : source.files.entrySet())
            {
                Path from = entry.path().resolve(item.getKey());
                Path to = staging.resolve(item.getKey());
                if (item.getValue().directory) Files.createDirectory(to);
                else if (to.getFileName().toString().equals("LOCK")) Files.createFile(to);
                else
                {
                    Files.copy(from, to, NOFOLLOW_LINKS);
                    if (!Files.isRegularFile(to, NOFOLLOW_LINKS) || Files.mismatch(from, to) != -1)
                        throw new IOException("Voxy copy verification failed: " + from);
                }
            }
            source.verify(entry.path(), entry.format);
            Manifest result = inspect(staging, entry.format);
            if (result == null || source.bytes != result.bytes || !source.identities.equals(result.identities)
                    || !source.files.keySet().equals(result.files.keySet()))
                throw new IOException("Invalid Voxy copy: " + staging);
            try (var registry = registry(entry.scope.base))
            {
                entry.scope.verify();
                if (!missing(target)) throw new FileAlreadyExistsException(target.toString());
                if (!entry.external) bind(entry.scope.world, entry.scope.base, entry.scope.id);
                // Same-directory publish without REPLACE_EXISTING. ATOMIC_MOVE can
                // silently replace an existing destination on some providers.
                Files.move(staging, target);
                published = true;
            }
        }
        finally
        {
            if (!published) removeKnownFiles(staging, source);
        }
    }

    private static void delete(Entry entry, Manifest source, DatabaseLocks locks) throws IOException
    {
        Path root = entry.path();
        Path isolated = root.resolveSibling(".halfmasa-delete-" + UUID.randomUUID());
        try (var registry = registry(entry.scope.base))
        {
            entry.scope.verify();
            source.verify(root, entry.format);
            // Windows rejects a directory rename if even our own LOCK probes are open.
            if (root.getFileSystem().getSeparator().equals("\\")) locks.release();
            Files.move(root, isolated);
        }
        locks.release();
        // A rejoin can recreate the original path. Never walk or remove that path again.
        source.verify(isolated, entry.format);
        removeKnownFiles(isolated, source);
    }

    private static void removeKnownFiles(Path root, Manifest manifest) throws IOException
    {
        for (Path relative : manifest.files.reversed().keySet())
        {
            Path path = root.resolve(relative);
            if (!checkDirectory(path.getParent())) continue;
            if (Files.notExists(path, NOFOLLOW_LINKS)) continue;
            var attr = attributes(path);
            if (attr.isOther() || attr.isSymbolicLink() || attr.isDirectory() != manifest.files.get(relative).directory)
                throw new IOException("Unexpected file during Voxy cleanup: " + path);
            Files.delete(path);
        }
        Files.delete(root);
    }

    private static boolean missing(Path path) throws IOException
    {
        return !checkDirectory(path.getParent()) || Files.notExists(path, NOFOLLOW_LINKS);
    }

    private record Identity(FileTime created, Object fileKey)
    {
        Identity(BasicFileAttributes attr) { this(attr.creationTime(), attr.fileKey()); }
    }

    private static Identity worldIdentity(Path world) throws IOException
    {
        if (!checkDirectory(world) || !Files.isRegularFile(world.resolve("level.dat"), NOFOLLOW_LINKS))
            throw new IOException("Missing or invalid world: " + world);
        return new Identity(attributes(world));
    }

    private static BasicFileAttributes attributes(Path path) throws IOException
    {
        return Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
    }

    private record Stamp(Identity identity, boolean directory, long size, FileTime modified) {}

    private static final class Manifest
    {
        final Identity root;
        final LinkedHashMap<Path, Stamp> files = new LinkedHashMap<>();
        final Map<Path, String> identities = new LinkedHashMap<>();
        long bytes;

        Manifest(Path path) throws IOException { root = new Identity(attributes(path)); }

        boolean sameStore(Manifest other)
        {
            return root.equals(other.root) && identities.equals(other.identities);
        }

        void verify(Path path, Format format) throws IOException
        {
            Manifest now = inspect(path, format);
            if (now == null || !sameStore(now) || !files.equals(now.files))
                throw new IOException("Voxy cache changed: " + path);
        }

        boolean add(Path base, Path file, boolean directory) throws IOException
        {
            var attr = attributes(file);
            if (attr.isOther() || attr.isSymbolicLink() || (directory ? !attr.isDirectory() : !attr.isRegularFile()))
                return false;
            files.put(base.relativize(file), new Stamp(new Identity(attr), directory, attr.size(), attr.lastModifiedTime()));
            if (!directory) bytes += attr.size();
            return true;
        }
    }

    // Only the default Voxy RocksDB layout is eligible. Foreign files, extra directory
    // levels, symlinks and Windows junctions make the entire selection ineligible.
    private static Manifest inspect(Path root, Format format) throws IOException
    {
        if (missing(root)) return null;
        var attrs = attributes(root);
        if (!attrs.isDirectory() || attrs.isOther() || attrs.isSymbolicLink()) return null;
        Manifest result = new Manifest(root);
        boolean compact = format != Format.NATIVE;
        try (var list = Files.newDirectoryStream(root))
        {
            for (Path item : list)
            {
                String name = item.getFileName().toString();
                if (name.equals("config.json"))
                {
                    if (!result.add(root, item, false)) return null;
                    String json = readMetadata(item).replaceAll("\\s+", "");
                    if (!json.contains("\"TYPE\":\"Serializer\"") || !json.contains("\"TYPE\":\"RocksDB\"")) return null;
                }
                else if (compact && name.equals(format.marker))
                {
                    if (!result.add(root, item, false) || format.recognizedFormat(root) == null) return null;
                }
                else
                {
                    if (!DIMENSION.matcher(name).matches() || !result.add(root, item, true)) return null;
                    Path database = item.resolve("storage");
                    if (!onlyChild(item, database) || !result.add(root, database, true)) return null;
                    if (compact)
                    {
                        database = database.resolve(COMPACT_DATABASE);
                        if (!onlyChild(database.getParent(), database) || !result.add(root, database, true)) return null;
                    }
                    if (!inspectDatabase(root, database, result)) return null;
                }
            }
        }
        if (result.identities.isEmpty() || !result.files.containsKey(Path.of("config.json"))
                || (compact && !result.files.containsKey(Path.of(format.marker)))) return null;
        return result;
    }

    private static boolean onlyChild(Path directory, Path expected) throws IOException
    {
        try (var children = Files.newDirectoryStream(directory))
        {
            var it = children.iterator();
            return it.hasNext() && it.next().equals(expected) && !it.hasNext();
        }
    }

    private static boolean inspectDatabase(Path root, Path db, Manifest result) throws IOException
    {
        try (var entries = Files.newDirectoryStream(db))
        {
            for (Path file : entries)
                if (!DB_FILE.matcher(file.getFileName().toString()).matches() || !result.add(root, file, false))
                    return false;
        }
        Path relative = root.relativize(db);
        Stamp lock = result.files.get(relative.resolve("LOCK"));
        if (lock == null || lock.size != 0 || !result.files.containsKey(relative.resolve("CURRENT"))
                || !result.files.containsKey(relative.resolve("IDENTITY"))) return false;
        String current = readMetadata(db.resolve("CURRENT")).strip();
        if (!current.matches("MANIFEST-[0-9]+") || !result.files.containsKey(relative.resolve(current))) return false;
        String identity = readMetadata(db.resolve("IDENTITY")).strip();
        if (identity.isBlank()) return false;
        result.identities.put(relative.resolve("IDENTITY"), identity);
        return true;
    }

    private static final class DatabaseLocks implements AutoCloseable
    {
        private final List<FileChannel> channels = new ArrayList<>();

        void acquire(Path file) throws IOException { channels.add(lock(file, false)); }
        @Override public void close() throws IOException { release(); }

        void release() throws IOException
        {
            IOException failure = null;
            for (FileChannel channel : channels.reversed())
            {
                try { channel.close(); }
                catch (IOException e)
                {
                    if (failure == null) failure = e;
                    else failure.addSuppressed(e);
                }
            }
            channels.clear();
            if (failure != null) throw failure;
        }
    }
}
//#endif
