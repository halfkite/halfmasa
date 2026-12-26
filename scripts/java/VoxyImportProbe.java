package io.github.halfmasa.voxysmoke;

import java.nio.file.*;
import java.util.Map;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.WorldSection;
import me.cortex.voxy.common.world.other.Mapper;
import me.cortex.voxy.common.world.service.VoxelIngestService;
import me.cortex.voxy.client.VoxyClientInstance;
import me.cortex.voxy.client.config.VoxyConfig;
import me.cortex.voxy.commonImpl.ImportManager;
import me.cortex.voxy.commonImpl.VoxyCommon;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import static io.github.halfmasa.xaerobinding.config.Configs.*;

// Compiled as VoxySmoke.java in a throwaway game directory by run_voxy_smoke.py.
public class VoxySmoke implements ClientModInitializer {
    private static final boolean UPGRADE = Boolean.getBoolean("halfmasa.test.upgrade");
    private static final boolean SEED = Boolean.getBoolean("halfmasa.test.seed");
    private static final boolean SURFACE = Boolean.getBoolean("halfmasa.test.surface");
    private record Parent(long[] values, byte mask) {}
    private static final Map<Long, Parent> originalParents = new java.util.HashMap<>();
    private enum Step {
        SOURCE, IMPORT_NATIVE, IMPORT_COMPACT, IMPORT_SURFACE, UPGRADE_V1, REOPEN_V1,
        REOPEN_SURFACE, LIVE_INGEST, REOPEN_LIVE, ROLLBACK
    }
    private static final java.util.Queue<Step> steps = new java.util.ArrayDeque<>();
    private static boolean running;
    private static Step active;
    private static int startTick = -1;

    public void onInitializeClient() {
        if (UPGRADE) {
            steps.add(Step.UPGRADE_V1);
            steps.add(Step.REOPEN_V1);
        } else {
            steps.add(Step.SOURCE);
            if (!SEED) steps.add(Step.IMPORT_NATIVE);
            steps.add(Step.IMPORT_COMPACT);
            if (SURFACE) {
                steps.add(Step.IMPORT_SURFACE);
                steps.add(Step.REOPEN_SURFACE);
                steps.add(Step.LIVE_INGEST);
                steps.add(Step.REOPEN_LIVE);
                steps.add(Step.ROLLBACK);
            }
        }
        running = true;
    }

    static void duplicate(Path source, Path destination) throws Exception {
        try (var files = Files.walk(source)) {
            for (Path file : files.toList()) {
                if (file.getFileName().toString().equals("session.lock")) continue;
                Path target = destination.resolve(source.relativize(file));
                if (Files.isDirectory(file)) Files.createDirectory(target);
                else Files.copy(file, target);
            }
        }
    }

    /** Small controlled structures in otherwise ordinary terrain. Only edit the new test world. */
    private static final class Surface {
        private static int pitX, pitZ, floorY;
        private static java.util.concurrent.CompletableFuture<Void> built;
        private static Path originalCompact;

        static boolean ready(Minecraft mc) {
            if (built == null) {
                var server = mc.getSingleplayerServer();
                Path game = mc.gameDirectory.toPath().toAbsolutePath().normalize();
                Path source = game.resolve("saves/terrain-source");
                if (!game.getParent().getParent().endsWith("build/voxy-smoke") ||
                        !server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                                .toAbsolutePath().normalize().equals(source)) throw new AssertionError("Fixture world");
                // The pit straddles an X chunk boundary, at least a chunk away from the player.
                pitX = ((mc.player.blockPosition().getX() >> 4) + 2) << 4;
                pitZ = (mc.player.blockPosition().getZ() & ~15) + 8;
                floorY = mc.level.getMinY() + 4;
                built = server.submit(() -> prepare(server.overworld()));
                return false;
            }
            if (!built.isDone()) return false;
            built.join();
            return true;
        }

        static void fill(ServerLevel world, Block block, int x, int y, int z, int endX, int endY, int endZ) {
            var state = block.defaultBlockState();
            for (var pos : BlockPos.betweenClosed(x, y, z, endX, endY, endZ)) {
                if (world.getBlockState(pos) != state)
                    world.setBlock(pos, state, Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            }
        }

        static void prepare(ServerLevel world) {
            int x = pitX, z = pitZ, top = world.getMaxY();
            fill(world, Blocks.ANDESITE, x - 7, floorY, z - 6, x + 6, 76, z + 6);
            fill(world, Blocks.AIR, x - 6, floorY + 1, z - 5, x + 5, top, z + 5);
            fill(world, Blocks.GRANITE, x - 6, floorY, z - 5, x + 5, floorY, z + 5);
            // Both rooms are underground and sealed. Only the second contains artificial blocks.
            for (int roomZ : new int[]{z, z - 32}) {
                int cx = x - 40;
                fill(world, Blocks.STONE, cx - 6, -4, roomZ - 6, cx + 6, 19, roomZ + 6);
                if (roomZ != z)
                    fill(world, Blocks.STONE_BRICKS, cx - 2, 3, roomZ - 2, cx + 2, 7, roomZ + 2);
                fill(world, Blocks.AIR, cx - 1, 4, roomZ - 1, cx + 1, 6, roomZ + 1);
            }
            // A large roofed clearing has neither sky light nor artificial blocks.
            fill(world, Blocks.STONE, x - 14, -4, z + 26, x - 2, 19, z + 38);
            fill(world, Blocks.AIR, x - 12, 4, z + 28, x - 5, 9, z + 35);
            // A dark 24x4x4 tunnel crosses the chunk seam at x. A recessed source and
            // a geode block in the floor used to protect each entire half independently.
            int tunnelZ = z + 16;
            fill(world, Blocks.DEEPSLATE, x - 15, -30, tunnelZ - 5, x + 14, -17, tunnelZ + 4);
            fill(world, Blocks.AIR, x - 12, -24, tunnelZ - 2, x + 11, -21, tunnelZ + 1);
            fill(world, Blocks.WATER, x - 6, -25, tunnelZ, x - 6, -25, tunnelZ);
            fill(world, Blocks.AMETHYST_BLOCK, x + 6, -25, tunnelZ, x + 6, -25, tunnelZ);
            int wx = x + 8, wz = z - 32;
            fill(world, Blocks.STONE, wx - 4, 25, wz - 4, wx + 4, 63, wz + 4);
            fill(world, Blocks.AIR, wx - 3, 63, wz - 3, wx + 3, top, wz + 3);
            fill(world, Blocks.WATER, wx - 3, 27, wz - 3, wx + 3, 62, wz + 3);
            fill(world, Blocks.SANDSTONE, wx - 3, 26, wz - 3, wx + 3, 26, wz + 3);
        }

        static Path root() {
            return ((VoxyClientInstance)VoxyCommon.getInstance()).getStorageBasePath().toAbsolutePath().normalize();
        }

        static void snapshot(Minecraft mc) throws Exception {
            // Capture all three after the first close, before any reopens rotate RocksDB logs.
            Path game = mc.gameDirectory.toPath().toAbsolutePath().normalize();
            Path base = game.resolve(".voxy/saves/singleplayer");
            for (String mode : new String[]{"native", "compact", "surface"}) {
                Path world = game.resolve("saves/import-" + mode);
                String id = java.util.UUID.fromString(Files.readString(
                        world.resolve("config/halfmasa/voxy-world-id")).strip()).toString();
                Path root = (mode.equals("native") ? base : base.resolve(mode + "-v1")).resolve(id);
                if (mode.equals("compact")) originalCompact = root;
                long bytes = 0;
                boolean database = false;
                try (var paths = Files.walk(root)) {
                    for (Path file : paths.filter(Files::isRegularFile).toList()) {
                        bytes += Files.size(file);
                        if (file.endsWith("CURRENT")) database = true;
                    }
                }
                if (!database) throw new AssertionError("No database for " + mode);
                System.out.println("VOXY_SMOKE CLOSED_BYTES " + mode + "=" + bytes);
            }
        }

        static void ingest(Minecraft mc) {
            for (int[] pos : new int[][]{{pitX - 1, pitZ}, {pitX, pitZ}, {pitX - 40, pitZ},
                    {pitX - 1, pitZ + 16}, {pitX, pitZ + 16},
                    {pitX - 40, pitZ - 32}, {pitX - 8, pitZ + 32}, {pitX + 8, pitZ - 32}}) {
                var chunk = mc.level.getChunk(pos[0] >> 4, pos[1] >> 4);
                if (!VoxelIngestService.tryAutoIngestChunk(chunk)) throw new AssertionError("Live ingest rejected");
            }
            // Replay the single-section update path used by Sodium at a separate test key.
            // Several rapid updates must leave the latest wall state in the stored LOD.
            var engine = me.cortex.voxy.commonImpl.WorldIdentifier.ofEngineNullable(mc.level);
            var raw = mc.level.getChunk((pitX - 40) >> 4, pitZ >> 4).getSection(mc.level.getSectionIndex(5));
            for (int revision = 0; revision < 8; revision++) {
                var copy = raw.copy();
                copy.setBlockState(3, 10, 3, (revision == 7 ? Blocks.GLASS : Blocks.BRICKS).defaultBlockState());
                if (!VoxelIngestService.rawIngest(engine, copy, 4096, 0, 4096, null, null))
                    throw new AssertionError("Raw ingest rejected");
            }
        }

        static void expect(WorldEngine engine, int x, int y, int z, Block expected) {
            expect(engine, x, y, z, expected, 0);
        }

        static void expect(WorldEngine engine, int x, int y, int z, Block expected, int level) {
            int sx = x >> level, sy = y >> level, sz = z >> level;
            var section = WorldSection._createRawUntrackedUnsafeSection(level, sx >> 5, sy >> 5, sz >> 5);
            if (engine.storage.loadSection(section) != 0)
                throw new AssertionError("Missing L" + level + " at " + x + "," + y + "," + z);
            long voxel = section._unsafeGetRawDataArray()[WorldSection.getIndex(sx & 31, sy & 31, sz & 31)];
            Block actual = Mapper.isAir(voxel) ? Blocks.AIR
                    : engine.getMapper().getBlockStateFromBlockId(Mapper.getBlockId(voxel)).getBlock();
            if (expected == null ? actual != Blocks.STONE && actual != Blocks.DEEPSLATE : actual != expected)
                throw new AssertionError(active + " L" + level + " at " + x + "," + y + "," + z + " expected " +
                        (expected == null ? "stone or deepslate" : expected) + ", got " + actual);
        }

        static void verify(Minecraft mc, String phase) {
            boolean cut = !phase.equals("ROLLBACK");
            if (cut ? !root().getParent().endsWith("surface-v1") : !root().equals(originalCompact))
                throw new AssertionError("Unexpected " + phase + " storage " + root());
            var engine = me.cortex.voxy.commonImpl.WorldIdentifier.ofEngineNullable(mc.level);
            int x = pitX, z = pitZ;
            for (int cx : new int[]{x - 1, x}) {
                expect(engine, cx, floorY, z, Blocks.GRANITE);
                expect(engine, cx, floorY + 1, z, Blocks.AIR);
                expect(engine, cx, 0, z, Blocks.AIR);
            }
            expect(engine, x - 7, -30, z, Blocks.ANDESITE);
            expect(engine, x + 6, -30, z, Blocks.ANDESITE);
            // The 2x2x2 cell around this point is entirely within the original cave.
            for (int level = 0; level <= 1; level++) expect(engine, x - 40, 5, z, cut ? null : Blocks.AIR, level);
            expect(engine, x - 40, 3, z - 32, Blocks.STONE_BRICKS);
            expect(engine, x - 40, 5, z - 32, Blocks.AIR);
            expect(engine, x - 8, 6, z + 32, Blocks.AIR);
            // Both 2x2x2 parent samples along the seam and those near the ends are pure
            // air in the control. Check the full-resolution cache and its regenerated L1.
            int tunnelZ = z + 16;
            for (int cx : new int[]{x - 10, x - 1, x, x + 9}) {
                for (int level = 0; level <= 1; level++)
                    expect(engine, cx, -24, tunnelZ, cut ? null : Blocks.AIR, level);
                if (!mc.level.getBlockState(new BlockPos(cx, -24, tunnelZ)).isAir())
                    throw new AssertionError("Cross-chunk tunnel changed in the actual world at x=" + cx);
            }
            expect(engine, x - 6, -25, tunnelZ, cut ? null : Blocks.WATER);
            expect(engine, x + 6, -25, tunnelZ, cut ? null : Blocks.AMETHYST_BLOCK);
            if (mc.level.getBlockState(new BlockPos(x - 6, -25, tunnelZ)).getBlock() != Blocks.WATER ||
                    mc.level.getBlockState(new BlockPos(x + 6, -25, tunnelZ)).getBlock() != Blocks.AMETHYST_BLOCK)
                throw new AssertionError("Tunnel floor changed in the actual world");
            expect(engine, x + 8, 26, z - 32, Blocks.SANDSTONE);
            for (int y : new int[]{27, 46, 62}) expect(engine, x + 8, y, z - 32, Blocks.WATER);
            if (phase.equals("LIVE")) {
                int base = 4096 << 4;
                expect(engine, base + 3, 10, base + 3, Blocks.GLASS);
                expect(engine, base + 8, 5, base + 8, null);
                System.out.println("VOXY_SMOKE SURFACE_PASS RAW");
            }
            if (!mc.level.getBlockState(new BlockPos(x - 40, 5, z)).isAir())
                throw new AssertionError("Fixture cave no longer empty in the actual world");
            System.out.println("VOXY_SMOKE SURFACE_PASS " + phase);
        }
    }

    static void inspect(Minecraft mc, String phase) throws Exception {
        var engine = me.cortex.voxy.commonImpl.WorldIdentifier.ofEngineNullable(mc.level);
        var field = engine.storage.getClass().getDeclaredField("database");
        field.setAccessible(true);
        var db = (me.cortex.voxy.common.config.storage.StorageBackend)field.get(engine.storage);
        var zstd = new me.cortex.voxy.common.config.compressors.ZSTDCompressor(1);
        var scratch = me.cortex.voxy.common.util.ThreadLocalMemoryBuffer.create(
                me.cortex.voxy.common.config.section.SectionSerializationStorage.BIGGEST_SERIALIZED_SECTION_SIZE);
        for (int level = 0; level <= 4; level++) {
            var keys = new java.util.HashSet<Long>();
            engine.storage.iteratePositions(level, keys::add);
            long bytes = 0;
            int compact = 0;
            int identical = 0;
            for (long key : keys) {
                var stored = db.getSectionData(key, scratch.createUntrackedUnfreeableReference());
                bytes += stored.size;
                long tag = zstd.decompress(stored).asByteBuffer().order(java.nio.ByteOrder.nativeOrder()).getLong();
                if (tag == ~key) compact++;
                else if (tag != key) throw new AssertionError("Invalid stored key");
                if (level > 0) {
                    var parent = WorldSection._createRawUntrackedUnsafeSection(level, WorldEngine.getX(key),
                            WorldEngine.getY(key), WorldEngine.getZ(key));
                    if (engine.storage.loadSection(parent) != 0) throw new AssertionError("Unreadable L" + level);
                    if (phase.equals("PRE")) {
                        originalParents.put(key, new Parent(parent._unsafeGetRawDataArray(), parent.getNonEmptyChildren()));
                    } else {
                        Parent old = originalParents.remove(key);
                        if (old != null && tag == ~key && old.mask() == parent.getNonEmptyChildren()
                                && java.util.Arrays.equals(old.values(), parent._unsafeGetRawDataArray())) identical++;
                    }
                }
            }
            System.out.println("VOXY_SMOKE " + phase + " L" + level + " total=" + keys.size() +
                    " compact=" + compact + " bytes=" + bytes + " unchangedConverted=" + identical);
            if (phase.equals("POST") && level > 0 && identical == 0)
                throw new AssertionError("No unchanged parent upgraded at L" + level);
        }
        if (phase.equals("POST") && !originalParents.isEmpty()) throw new AssertionError("Lost parent keys");
        zstd.close();
    }

    private static void next(Minecraft mc) throws Exception {
        active = steps.poll();
        if (active == null) {
            running = false;
            if (SEED) System.out.println("VOXY_SMOKE OLD_CACHE_SAVED");
            else {
                System.out.println("VOXY_SMOKE IMPORT_DONE");
                System.out.println("VOXY_SMOKE DISCONNECTED");
            }
            mc.stop();
            return;
        }
        System.out.println("VOXY_SMOKE STEP " + active);
        VoxyConfig.CONFIG.enabled = active != Step.SOURCE;
        VoxyConfig.CONFIG.ingestEnabled = active == Step.LIVE_INGEST;
        if (active == Step.SOURCE) {
            mc.createWorldOpenFlows().createFreshLevel("terrain-source",
                new LevelSettings("Import test", GameType.SURVIVAL,
                    new LevelSettings.DifficultySettings(Difficulty.PEACEFUL,false,false),
                    true, WorldDataConfiguration.DEFAULT),
                new WorldOptions(123L,false,false), WorldPresets::createNormalWorldDimensions, mc.gui.screen());
            return;
        }

        // The compact control doubles as the live test world, using a separate surface cache.
        // Switching back must restore the unmodified cave from the initial compact import.
        String world = switch (active) {
            case IMPORT_NATIVE -> "import-native";
            case IMPORT_SURFACE, REOPEN_SURFACE -> "import-surface";
            default -> "import-compact";
        };
        if (active == Step.IMPORT_NATIVE || active == Step.IMPORT_COMPACT || active == Step.IMPORT_SURFACE) {
            var saves = mc.gameDirectory.toPath().resolve("saves");
            duplicate(saves.resolve("terrain-source"), saves.resolve(world));
        }
        VOXY_COMPACT_STORAGE.setBooleanValue(active != Step.IMPORT_NATIVE);
        VOXY_EXTERNAL_STORAGE.setBooleanValue(true);
        if (SURFACE) {
            if (active == Step.REOPEN_SURFACE) Surface.snapshot(mc);
            VOXY_SURFACE_ONLY.setBooleanValue(switch (active) {
                case IMPORT_SURFACE, REOPEN_SURFACE, LIVE_INGEST, REOPEN_LIVE -> true;
                default -> false;
            });
            VOXY_PROTECT_PERIMETERS.setBooleanValue(true);
            VOXY_PROTECT_BUILDS.setBooleanValue(true);
        }
        mc.createWorldOpenFlows().openWorld(world, () -> { throw new AssertionError("Cannot open " + world); });
    }

    private static boolean imported(Minecraft mc) throws Exception {
        if (startTick < 0) {
            if (active == Step.UPGRADE_V1) inspect(mc, "PRE");
            startTick = mc.player.tickCount;
            System.out.println("VOXY_SMOKE /voxy import current " + active);
            mc.getConnection().sendCommand("voxy import current");
            return false;
        }
        if (mc.player.tickCount - startTick < 80) return false;
        var manager = VoxyCommon.getInstance().getImportManager();
        var jobs = ImportManager.class.getDeclaredField("activeImporters");
        jobs.setAccessible(true);
        synchronized (manager) {
            return ((Map<?,?>) jobs.get(manager)).isEmpty();
        }
    }

    public static void frame(Minecraft mc) {
        if (!running || mc.gui.overlay() != null) return;
        try {
            if (active == null) {
                if (mc.gui.screen() instanceof TitleScreen) next(mc);
                return;
            }
            if (mc.level == null || mc.player == null || mc.player.tickCount < 50) return;
            switch (active) {
                case SOURCE -> {
                    if (SURFACE && !Surface.ready(mc)) return;
                    if (mc.player.tickCount < 120) return;
                }
                case IMPORT_NATIVE, IMPORT_COMPACT, IMPORT_SURFACE, UPGRADE_V1 -> {
                    if (!imported(mc)) return;
                }
                case REOPEN_V1 -> inspect(mc, "POST");
                case LIVE_INGEST -> {
                    if (startTick < 0) {
                        Surface.ingest(mc);
                        startTick = mc.player.tickCount;
                    }
                    if (mc.player.tickCount - startTick < 60) return;
                }
                case REOPEN_SURFACE -> Surface.verify(mc, "IMPORT");
                case REOPEN_LIVE -> Surface.verify(mc, "LIVE");
                case ROLLBACK -> Surface.verify(mc, "ROLLBACK");
            }
            active = null;
            startTick = -1;
            mc.disconnect(new TitleScreen(), false);
        } catch (Exception e) { throw new IllegalStateException("Import step " + active, e); }
    }
}
