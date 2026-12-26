"""Exercise the 26.3 Voxy path and manual operation policy using disposable files only."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "src/main/java/io/github/halfmasa/xaerobinding/feature/voxy"
HARNESS = r'''
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyPaths;
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyCacheFiles;
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyCacheFiles.Entry;
import static io.github.halfmasa.xaerobinding.feature.voxy.VoxyCacheFiles.Operation.*;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.List;
import java.util.UUID;

public class VoxyPathCheck {
    static Path game;
    static final Path BINDING = Path.of("config/halfmasa/voxy-world-id");
    static final String V1 = "halfmasa-compact-v1";
    static final String V2 = "halfmasa-compact-v2";
    static final String MARKER = "." + V1;
    static final String SURFACE = "halfmasa-surface-v1";
    static final String SURFACE_MARKER = "." + SURFACE;
    static final String OVERWORLD = "0123456789abcdef0123456789abcdef";
    static final String END = "fedcba9876543210fedcba9876543210";
    static final String CONFIG = """
        { "version": 1, "disabled": false, "sectionStorageConfig": { "TYPE": "Serializer",
          "storage": { "TYPE": "CompressionAdaptor", "compressor": { "TYPE": "ZSTD", "compressionLevel": 1 },
                       "delegate": { "TYPE": "RocksDB" } } } }
        """;

    static void check(boolean ok, String reason) { if (!ok) throw new AssertionError(reason); }
    interface Attempt { void run() throws IOException; }
    static void fails(Attempt action, String reason) throws IOException {
        try { action.run(); } catch (IOException expected) { return; }
        throw new AssertionError(reason);
    }
    static Path resolve(Path world, boolean external, boolean compact) throws IOException {
        return VoxyPaths.resolve(world.resolve("voxy"), game, world, external, compact);
    }
    static Path surfaceRoot(Path world, boolean external) throws IOException {
        return VoxyPaths.resolve(world.resolve("voxy"), game, world, external, true, true);
    }
    static Path world(String name) throws IOException {
        Path world = Files.createDirectories(game.resolve("saves").resolve(name));
        Files.writeString(world.resolve("level.dat"), "vanilla");
        return world;
    }
    static Path database(Path root, String dimension, boolean compact) {
        return root.resolve(dimension).resolve("storage").resolve(compact ? "halfmasa-v1" : "");
    }
    static void fakeStore(Path root, boolean compact) throws IOException {
        Files.createDirectories(root);
        Files.writeString(root.resolve("config.json"), CONFIG);
        for (String dimension : List.of(OVERWORLD, END)) {
            Path db = Files.createDirectories(database(root, dimension, compact));
            Files.createFile(db.resolve("LOCK"));
            Files.writeString(db.resolve("IDENTITY"), UUID.randomUUID().toString());
            Files.writeString(db.resolve("CURRENT"), "MANIFEST-000011\n");
            Files.writeString(db.resolve("MANIFEST-000011"), "manifest");
            Files.writeString(db.resolve("000008.sst"), dimension);
            Files.writeString(db.resolve("LOG.old.1797467577865313"), "previous");
        }
    }
    static void assertCopy(Path source, Path target) throws IOException {
        try (var paths = Files.walk(source)) {
            for (Path file : paths.filter(Files::isRegularFile).toList()) {
                Path to = target.resolve(source.relativize(file));
                check(!Files.isSameFile(file, to) && Files.mismatch(file, to) == -1, "bad copy " + to);
            }
        }
    }
    static void transfer() throws IOException {
        Path world = world("测试 A");
        Path local = resolve(world, false, false);
        check(local.equals(world.resolve("voxy")), "wrong default path");
        fakeStore(local, false);
        var initial = VoxyCacheFiles.scan(game, world, local);
        check(!Files.exists(game.resolve(".voxy")) && !Files.exists(world.resolve("config")), "scan has side effects");
        check(initial.size() == 6 && initial.stream().filter(Entry::active).count() == 1, "wrong cache count");
        Entry source = initial.get(0);
        check(source.active() && source.canCopy() && !source.canDelete() && source.bytes() > 0, "native active actions");
        check(!initial.get(1).exists() && initial.get(1).bytes() == 0, "nonexistent cache");
        fails(() -> VoxyCacheFiles.execute(DELETE, source, local), "deleted active cache");
        fails(() -> VoxyCacheFiles.execute(COPY, source, source.target()), "changed session");
        Path lock = database(local, END, false).resolve("LOCK");
        try (var db = FileChannel.open(lock, StandardOpenOption.WRITE); var held = db.lock()) {
            fails(() -> VoxyCacheFiles.execute(COPY, source, local), "copied a locked store");
            check(Files.notExists(source.target()), "partial copy");
        }
        // The active world may flush more terrain after the confirmation.
        Files.writeString(database(local, OVERWORLD, false).resolve("000009.sst"), "flushed");
        VoxyCacheFiles.execute(COPY, source, local);
        Path outside = source.target();
        check(outside.getParent().equals(game.resolve(".voxy/saves/singleplayer")), "wrong external root");
        check(resolve(world, true, false).equals(outside), "lost first external binding");
        check(resolve(world, false, false).equals(local), "wrong local binding");
        assertCopy(local, outside);
        Files.writeString(database(outside, OVERWORLD, false).resolve("000009.sst"), "remote");
        fails(() -> VoxyCacheFiles.execute(COPY, source, local), "overwrote existing target");
        var entries = VoxyCacheFiles.scan(game, world, outside);
        Entry unused = entries.get(0);
        check(!unused.canCopy() && unused.canDelete() && !entries.get(1).canDelete(), "wrong target actions");
        Files.writeString(database(local, END, false).resolve("000008.sst"), "idle changed");
        fails(() -> VoxyCacheFiles.execute(DELETE, unused, outside), "deleted modified cache");
        Entry fresh = VoxyCacheFiles.scan(game, world, outside).get(0);
        VoxyCacheFiles.execute(DELETE, fresh, outside);
        check(Files.notExists(local) && Files.exists(outside), "wrong deletion target");
        check(Files.readString(world.resolve("level.dat")).equals("vanilla"), "world data changed");
        check(resolve(world, false, false).equals(local) && Files.notExists(local), "auto-restored native store");
        Entry reverse = VoxyCacheFiles.scan(game, world, outside).get(1);
        VoxyCacheFiles.execute(COPY, reverse, outside);
        assertCopy(outside, local);
        check(Files.readString(database(local, OVERWORLD, false).resolve("000009.sst")).equals("remote"),
              "reverse copy lost updates");
    }

    static void compact() throws IOException {
        Path world = world("old compact");
        Path local = resolve(world, false, false);
        fakeStore(local, false);
        Path compact = resolve(world, false, true);
        check(VoxyPaths.isCompact(compact) && Files.readString(compact.resolve(MARKER)).equals(V2), "new marker");
        fakeStore(compact, true);
        Files.writeString(compact.resolve(MARKER), V1);
        Path outside = resolve(world, true, false);
        check(Files.exists(local) && Files.notExists(outside) && Files.exists(compact), "toggle relocated data");
        var toCopy = VoxyCacheFiles.scan(game, world, local).get(2);
        check(toCopy.canCopy() && toCopy.canDelete() && toCopy.compact() && !toCopy.external(), "compact actions");
        check(Files.readString(compact.resolve(MARKER)).equals(V1), "scan changed legacy marker");
        Path lock = database(compact, OVERWORLD, true).resolve("LOCK");
        try (var db = FileChannel.open(lock, StandardOpenOption.WRITE); var held = db.lock()) {
            fails(() -> VoxyCacheFiles.execute(COPY, toCopy, local), "copied locked compact cache");
            fails(() -> VoxyCacheFiles.execute(DELETE, toCopy, local), "deleted locked compact cache");
        }
        VoxyCacheFiles.execute(COPY, toCopy, local);
        assertCopy(compact, toCopy.target());
        check(Files.readString(toCopy.target().resolve(MARKER)).equals(V1), "copy changed legacy marker");
        Path external = resolve(world, true, true);
        check(external.equals(toCopy.target()) && VoxyPaths.isCompact(external), "compact location changed");
        check(Files.readString(external.resolve(MARKER)).equals(V2), "legacy marker not upgraded on open");
        check(Files.readString(compact.resolve(MARKER)).equals(V1), "inactive marker changed");
        resolve(world, false, true);
        check(Files.exists(external) && Files.exists(compact) && Files.exists(local), "lost cache after toggle");
        Entry stale = VoxyCacheFiles.scan(game, world, compact).get(3);
        check(stale.external() && stale.canDelete(), "external residual actions");
        VoxyCacheFiles.execute(DELETE, stale, compact);
        check(Files.notExists(external) && Files.exists(compact) && Files.exists(local), "deleted wrong store");
        Files.writeString(compact.resolve(MARKER), V1 + "\n");
        fails(() -> resolve(world, false, true), "silently upgraded malformed legacy marker");
        var broken = VoxyCacheFiles.scan(game, world, local);
        check(broken.get(0).canCopy() && !broken.get(2).recognized() && !broken.get(2).canDelete(),
              "malformed marker exposed the broken cache or blocked the healthy one");
    }

    static void surface() throws IOException {
        Path world = world("surface cache");
        Path vanilla = resolve(world, false, false);
        check(VoxyPaths.resolve(vanilla, game, world, false, false, true).equals(vanilla),
                "surface enabled without compact storage");
        fakeStore(vanilla, false);
        Path compact = resolve(world, false, true);
        fakeStore(compact, true);
        Path surface = surfaceRoot(world, false);
        check(surface.equals(world.resolve("voxy-" + SURFACE)) && VoxyPaths.isSurface(surface)
                && VoxyPaths.isCompact(surface) && !VoxyPaths.isSurface(compact) && !VoxyPaths.isSurface(vanilla),
                "surface path or codec overlap");
        check(Files.readString(surface.resolve(SURFACE_MARKER)).equals(SURFACE)
                && Files.notExists(surface.resolve(MARKER)), "surface marker collision");
        fakeStore(surface, true);
        var entries = VoxyCacheFiles.scan(game, world, surface);
        Entry active = entries.get(4);
        check(entries.stream().map(Entry::path).distinct().count() == 6 && active.surface() && active.compact()
                && active.active() && active.canCopy() && !active.canDelete(), "surface scan");
        check(entries.get(5).surface() && entries.get(5).external() && !entries.get(5).exists(),
                "missing external surface slot");
        fails(() -> VoxyCacheFiles.execute(DELETE, active, surface), "deleted live surface cache");
        VoxyCacheFiles.execute(COPY, active, surface);
        Path outside = surfaceRoot(world, true);
        check(outside.getParent().equals(game.resolve(".voxy/saves/singleplayer/surface-v1"))
                && active.target().equals(outside) && VoxyPaths.isSurface(outside) && VoxyPaths.isCompact(outside),
                "external surface path");
        assertCopy(surface, outside);
        Path remoteCompact = resolve(world, true, true);
        Path remoteNative = VoxyPaths.resolve(vanilla, game, world, true, false, true);
        check(!remoteNative.equals(outside) && remoteNative.equals(resolve(world, true, false))
                && !remoteCompact.equals(outside) && !VoxyPaths.isSurface(remoteCompact),
                "other modes reopened surface cache");
        check(surfaceRoot(world, false).equals(surface) && surfaceRoot(world, true).equals(outside),
                "toggle did not return to same surface roots");
        assertCopy(surface, outside);
        Entry stale = VoxyCacheFiles.scan(game, world, outside).get(4);
        check(stale.canDelete() && !stale.canCopy(), "surface residual actions");
        VoxyCacheFiles.execute(DELETE, stale, outside);
        check(Files.notExists(surface) && Files.exists(outside) && Files.exists(compact)
                && Files.exists(vanilla) && Files.exists(remoteCompact), "deleted wrong root");
        Entry reverse = VoxyCacheFiles.scan(game, world, outside).get(5);
        VoxyCacheFiles.execute(COPY, reverse, outside);
        assertCopy(outside, surface);
        Files.writeString(surface.resolve(SURFACE_MARKER), V2);
        fails(() -> surfaceRoot(world, false), "opened compact marker as surface");
        check(!VoxyCacheFiles.scan(game, world, outside).get(4).canDelete(), "deleted malformed surface store");
        Files.writeString(surface.resolve(SURFACE_MARKER), SURFACE);
        Files.writeString(surface.resolve(MARKER), V2);
        fails(() -> surfaceRoot(world, false), "accepted both formats in one root");
        check(!VoxyCacheFiles.scan(game, world, outside).get(4).recognized(), "recognized mixed-mode store");
        Files.writeString(compact.resolve(MARKER), SURFACE);
        fails(() -> resolve(world, false, true), "opened surface marker as ordinary compact");
    }

    static void identity() throws IOException {
        Path original = world("rename");
        Path outside = resolve(original, true, false);
        fakeStore(outside, false);
        Path renamed = Files.move(original, original.resolveSibling("renamed"));
        check(resolve(renamed, true, false).equals(outside), "rename lost binding");
        Path copy = world("copy");
        Files.createDirectories(copy.resolve(BINDING).getParent());
        Files.copy(renamed.resolve(BINDING), copy.resolve(BINDING));
        check(!resolve(copy, true, false).equals(outside), "world copy shared original binding");
        Path nativePath = renamed.resolve("voxy");
        fakeStore(nativePath, false);
        Entry stale = VoxyCacheFiles.scan(game, renamed, outside).get(0);
        String id = Files.readString(renamed.resolve(BINDING));
        Path owner = game.resolve(".voxy/saves/singleplayer/.owners").resolve(id);
        Files.writeString(owner, "\0");
        fails(() -> resolve(renamed, true, false), "accepted malformed owner");
        Files.writeString(renamed.resolve(BINDING), "../../other");
        fails(() -> resolve(renamed, true, false), "accepted traversal marker");
        fails(() -> VoxyCacheFiles.execute(DELETE, stale, outside), "deleted after binding changed");
        check(Files.exists(nativePath), "lost store after binding error");
    }

    static void foreign() throws IOException {
        Path world = world("foreign");
        Path local = resolve(world, false, false);
        Path outside = resolve(world, true, false);
        fakeStore(local, false);
        fakeStore(outside, false);
        Path unknown = Files.writeString(local.resolve("my-file.txt"), "keep");
        Entry entry = VoxyCacheFiles.scan(game, world, outside).get(0);
        check(!entry.canDelete() && !entry.canCopy() && entry.bytes() == -1, "recognized foreign files");
        fails(() -> VoxyCacheFiles.execute(DELETE, entry, outside), "deleted mixed store");
        check(Files.exists(unknown), "foreign data lost");
        Path collision = Files.createDirectories(world.resolve("voxy-" + V1));
        check(!VoxyPaths.isCompact(collision), "claimed unknown compact directory");
        fails(() -> resolve(world, false, true), "opened unrelated directory");
        fails(() -> VoxyCacheFiles.scan(game, world, game), "accepted unrelated active path");
        fails(() -> VoxyCacheFiles.scan(game, null, local), "accepted missing world");
    }

    static void changed() throws IOException {
        Path world = world("changed");
        Path local = resolve(world, false, false);
        Path outside = resolve(world, true, false);
        fakeStore(local, false);
        Entry candidate = VoxyCacheFiles.scan(game, world, local).get(0);
        fakeStore(outside, false);
        fails(() -> VoxyCacheFiles.execute(COPY, candidate, local), "overwrote newly created destination");
        Entry idle = VoxyCacheFiles.scan(game, world, local).get(1);
        Files.move(outside, outside.resolveSibling("old-residual"));
        fakeStore(outside, false);
        fails(() -> VoxyCacheFiles.execute(DELETE, idle, local), "deleted replacement store");
        check(Files.exists(outside) && Files.exists(outside.resolveSibling("old-residual")), "lost replaced store");
        Path malformed = database(outside, OVERWORLD, false).resolve("CURRENT");
        Files.writeString(malformed, "../MANIFEST-000011");
        check(!VoxyCacheFiles.scan(game, world, local).get(1).canDelete(), "accepted malformed manifest pointer");
    }

    static void servers() throws IOException {
        Path saves = game.resolve(".voxy/saves");
        Path sameName = Files.createDirectories(saves.resolve("voxy-" + V1));
        Files.writeString(sameName.resolve(MARKER), V1);
        check(!VoxyPaths.isCompact(sameName), "mistook a native server directory for compact data");
        Path server = saves.resolve("example.org_25565");
        check(VoxyPaths.resolve(server, game, null, true, false).equals(server), "changed original server");
        Path mp = VoxyPaths.resolve(server, game, null, true, true);
        check(VoxyPaths.isCompact(mp) && mp.startsWith(game.resolve(".voxy")) && !mp.startsWith(saves),
              "server compact path overlaps native server roots");
        check(!mp.equals(VoxyPaths.resolve(saves.resolve("other"), game, null, false, true)), "server collision");
        Path surface = VoxyPaths.resolve(server, game, null, true, true, true);
        check(!surface.equals(mp) && surface.getParent().equals(game.resolve(".voxy/" + SURFACE))
                && VoxyPaths.isSurface(surface) && VoxyPaths.isCompact(surface) && !VoxyPaths.isSurface(mp),
                "server surface cache overlap");
        check(VoxyPaths.resolve(server, game, null, false, false, true).equals(server),
                "server surface mode enabled without compact");
        check(!VoxyPaths.resolve(saves.resolve("other"), game, null, false, true, true).equals(surface),
                "surface server collision");
        Path sameSurface = Files.createDirectories(saves.resolve("voxy-" + SURFACE));
        Files.writeString(sameSurface.resolve(SURFACE_MARKER), SURFACE);
        check(!VoxyPaths.isSurface(sameSurface), "server name misidentified as singleplayer surface root");
        for (String name : new String[]{"realms", "UNKNOWN", "../escape", "sub/path", "voxy-halfmasa-compact-v1/.."}) {
            Path invalid = saves.resolve(name);
            check(VoxyPaths.resolve(invalid, game, null, true, true).equals(invalid), "overrode " + name);
            check(VoxyPaths.resolve(invalid, game, null, true, true, true).equals(invalid),
                    "surface mode overrode " + name);
        }
    }

    public static void main(String[] args) throws Exception {
        game = Files.createDirectories(Path.of(args[0]).resolve("游戏 26.3"));
        transfer();
        compact();
        surface();
        identity();
        foreign();
        changed();
        servers();
        System.out.println("VOXY_PATHS_PASS");
    }
}
'''


class VoxyPathsTest(unittest.TestCase):
    def test_paths(self):
        with tempfile.TemporaryDirectory() as work:
            harness = Path(work) / "VoxyPathCheck.java"
            harness.write_text(HARNESS, encoding="utf-8")
            subprocess.run(["javac", "-encoding", "UTF-8", "-d", work, str(SOURCE / "VoxyPaths.java"),
                            str(SOURCE / "VoxyCacheFiles.java"), str(harness)], check=True)
            subprocess.run(["java", "-cp", work, "VoxyPathCheck", work], check=True)


if __name__ == "__main__":
    unittest.main()
