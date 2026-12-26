package io.github.halfmasa.xaerobinding.feature.voxy.predict;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.XaeroWorldBinding;
import io.github.halfmasa.xaerobinding.config.Configs;
import net.minecraft.world.level.Level;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.WorldSection;
import me.cortex.voxy.common.world.other.Mapper;
import me.cortex.voxy.commonImpl.WorldIdentifier;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicIntegerArray;

import static io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionArea.*;
import static io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionSampler.*;

/**
 * Only render workers see the composite array. The world updater, save queue and the
 * section tracker always hold Voxy's original arrays and child occupancy masks.
 */
public final class PredictionOverlay
{
    public interface Nodes {
        void halfmasa$invalidate(WorldEngine engine, long key);
        Object halfmasa$router();
    }

    private static volatile PredictionOverlay current;
    private final WorldEngine engine;
    private final Nodes nodes;
    private final Map<Long, Set<Long>> requests = new ConcurrentHashMap<>();
    private final Set<Long> invalid = ConcurrentHashMap.newKeySet();
    private final Queue<Long> refresh = new ConcurrentLinkedQueue<>();
    private final Map<Material, Long> materials = new ConcurrentHashMap<>();
    // Real coverage belongs to this engine, including air-only updates. Keep it
    // when changing tree density, switching prediction caches or reloading tiles.
    private final Map<Long, BitSet> captured = new HashMap<>();
    private volatile Layer layer;

    private PredictionOverlay(WorldEngine engine, Nodes nodes)
    {
        this.engine = engine;
        this.nodes = nodes;
    }

    public static void bind(WorldEngine engine, Nodes nodes)
    {
        current = new PredictionOverlay(engine, nodes);
    }

    public static void unbind(Nodes nodes)
    {
        PredictionOverlay overlay = current;
        if (overlay != null && overlay.nodes == nodes) current = null;
    }

    static boolean pending()
    {
        PredictionOverlay overlay = current;
        return overlay != null && (overlay.layer != null || !overlay.refresh.isEmpty());
    }

    // Voxy's router owns the lifetime of each watch. Keeping only those keys avoids
    // retaining every LOD ever visited while moving around a large world.
    public static void watch(Object router, long key, boolean add)
    {
        PredictionOverlay overlay = current;
        if (overlay == null || overlay.nodes.halfmasa$router() != router) return;
        long id = region(key).key();
        if (add) overlay.requests.computeIfAbsent(id, k -> ConcurrentHashMap.newKeySet()).add(key);
        else overlay.requests.computeIfPresent(id, (ignored, keys) -> {
            keys.remove(key);
            return keys.isEmpty() ? null : keys;
        });
    }

    static void tick(ClientLevel level, PredictionStore store)
    {
        PredictionOverlay overlay = current;
        if (overlay == null || !overlay.engine.isLive() || WorldIdentifier.ofEngineNullable(level) != overlay.engine) return;
        Layer old = overlay.layer;
        int density = store != null && store.step() < 8 && level.dimension().equals(Level.OVERWORLD)
                && Configs.VOXY_PREDICT_TREES.getBooleanValue() ? Configs.VOXY_PREDICT_DENSITY.getIntegerValue() : 0;
        if (!Objects.equals(old == null ? null : old.store, store) || old != null && density != old.density)
        {
            Layer next = store == null ? null : overlay.new Layer(store, level.registryAccess().lookupOrThrow(Registries.BIOME), density);
            synchronized (overlay.captured) { overlay.layer = next; }
            overlay.requests.values().forEach(overlay::invalidate);
        }
        // Refresh only sections previously requested for rendering. Bound the work per tick.
        for (int n = 0; n < 64; n++)
        {
            Long key = overlay.refresh.poll();
            if (key == null) break;
            overlay.invalid.remove(key);
            overlay.nodes.halfmasa$invalidate(overlay.engine, key);
        }
    }

    private void invalidate(Set<Long> keys)
    {
        if (keys != null) for (Long key : keys) if (invalid.add(key)) refresh.add(key);
    }

    // Rebuild both sides of shared faces, even when the adjacent column lives
    // in another 512-block region. All vertical levels in the footprint are included.
    private void invalidate(int x, int z, int size)
    {
        int xEnd = x + size - 1, zEnd = z + size - 1;
        for (int rz = (z - 1) >> REGION_SHIFT; rz <= (zEnd + 1) >> REGION_SHIFT; rz++)
        for (int rx = (x - 1) >> REGION_SHIFT; rx <= (xEnd + 1) >> REGION_SHIFT; rx++)
        {
            Set<Long> keys = requests.get(pack(rx, rz));
            if (keys == null) continue;
            for (long key : keys)
            {
                int shift = WorldEngine.getLevel(key) + 1;
                int sx = WorldEngine.getX(key) << shift, sz = WorldEngine.getZ(key) << shift;
                int width = 1 << shift;
                int dx = Math.max(0, Math.max(sx - xEnd, x - sx - width + 1));
                int dz = Math.max(0, Math.max(sz - zEnd, z - sz - width + 1));
                if (dx <= 1 && dz <= 1 && invalid.add(key)) refresh.add(key);
            }
        }
    }

    static void changed(PredictionStore store, Region region)
    {
        PredictionOverlay overlay = current;
        if (overlay == null) return;
        Layer active = overlay.layer;
        if (active == null || !store.equals(active.store)) return;
        synchronized (overlay.captured) { active.tiles.remove(region.key()); }
        overlay.invalidate(region.x() << REGION_SHIFT, region.z() << REGION_SHIFT, SIDE);
    }

    /** A real update owns its entire horizontal chunk, including empty vertical sections. */
    public static void captured(WorldEngine engine, int cx, int cz)
    {
        PredictionOverlay overlay = current;
        if (overlay == null || overlay.engine != engine) return;
        long region = pack(cx >> REGION_SHIFT, cz >> REGION_SHIFT);
        int i = index(cx, cz);
        synchronized (overlay.captured)
        {
            BitSet real = overlay.captured.get(region);
            if (real == null || real.get(i)) return;
            real.set(i);
            if (overlay.layer == null) return;
            var slot = overlay.layer.tiles.get(region);
            if (slot != null && slot.loaded != null && (slot.loaded == Tile.MISSING || !slot.loaded.takeover(i))) return;
        }
        overlay.invalidate(cx, cz, 1);
    }

    private static Region region(long key)
    {
        int shift = WorldEngine.MAX_LOD_LAYER - WorldEngine.getLevel(key);
        return new Region(WorldEngine.getX(key) >> shift, WorldEngine.getZ(key) >> shift);
    }

    public static boolean requested(WorldEngine engine, long key)
    {
        PredictionOverlay overlay = current;
        if (overlay == null || overlay.engine != engine) return false;
        Layer layer = overlay.layer;
        return layer != null && layer.tile(engine, region(key)).mask(key) != 0;
    }

    public static byte children(WorldEngine engine, WorldSection section)
    {
        byte real = section.getNonEmptyChildren();
        PredictionOverlay overlay = current;
        if (real == -1 || overlay == null || engine != overlay.engine) return real;
        Layer layer = overlay.layer;
        if (layer == null) return real;
        return (byte) (real | layer.tile(engine, region(section.key)).mask(section.key));
    }

    public static byte children(Nodes nodes, WorldSection section)
    {
        PredictionOverlay overlay = current;
        return overlay != null && overlay.nodes == nodes ? children(overlay.engine, section) : section.getNonEmptyChildren();
    }

    private final class Layer
    {
        final PredictionStore store;
        final Registry<Biome> biomes;
        final int density;
        final long salt;
        // 128 regions at the finest setting hold at most 64 MiB of raw columns.
        final LinkedHashMap<Long, Slot> tiles = new LinkedHashMap<>(128, 0.75f, true);

        private static final class Slot
        {
            volatile Tile loaded;
        }

        Layer(PredictionStore store, Registry<Biome> biomes, int density)
        {
            this.density = density;
            // Existing cache keys contain the hashed seed followed by the sample spacing.
            String key = store.directory().getFileName().toString();
            this.salt = UUID.nameUUIDFromBytes(key.substring(0, key.lastIndexOf('-'))
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8)).getMostSignificantBits();
            this.store = store;
            this.biomes = biomes;
        }

        Tile tile(WorldEngine engine, Region region)
        {
            Slot slot;
            synchronized (captured)
            {
                slot = tiles.computeIfAbsent(region.key(), ignored -> new Slot());
                if (tiles.size() > 128) tiles.pollFirstEntry();
            }
            if (slot.loaded != null) return slot.loaded;
            // Never hold the global cache lock across IO or WorldEngine acquisition.
            synchronized (slot)
            {
                if (slot.loaded != null) return slot.loaded;
                Tile tile = Tile.MISSING;
                try
                {
                    long[][] columns = store.read(region);
                    if (columns != null)
                    {
                        synchronized (captured) { captured.computeIfAbsent(region.key(), k -> new BitSet(COUNT)); }
                        tile = new Tile(engine, region, columns, this);
                    }
                }
                catch (IOException e)
                {
                    XaeroWorldBinding.LOGGER.warn("Cannot load predicted Voxy region {}", region, e);
                }
                synchronized (captured)
                {
                    if (tile != Tile.MISSING)
                    {
                        BitSet real = captured.get(region.key());
                        for (int i = real.nextSetBit(0); i >= 0; i = real.nextSetBit(i + 1))
                            tile.takeover(i);
                    }
                    slot.loaded = tile;
                }
                return tile;
            }
        }
    }

    private static final class Tile
    {
        static final Tile MISSING = new Tile();
        final long[][] chunks;
        final AtomicIntegerArray vertical;

        final PredictionTrees.Tree[][] trees;

        private Tile() { chunks = null; vertical = null; trees = null; }

        Tile(WorldEngine engine, Region region, long[][] chunks, Layer layer)
        {
            trees = layer.density > 0 ? new PredictionTrees.Tree[COUNT][] : null;
            this.chunks = chunks;
            int[] groups = new int[COUNT];
            for (int i = 0; i < COUNT; i++)
            {
                if (chunks[i] == null) continue;
                for (long c : chunks[i])
                {
                    if (c == 0) continue;
                    // Include crowns that reach a new vertical section from a neighbouring column.
                    int extra = trees == null ? 0 : PredictionTrees.MAX_HEIGHT + PredictionTrees.MAX_SLOPE;
                    groups[i] |= span(bottom(c), fluidTop(c) + extra);
                    if (ceiling(c) != Integer.MAX_VALUE) groups[i] |= span(ceiling(c), 127);
                }
            }
            // L4 has one column per Minecraft chunk. Two existing parent sections cover
            // the full vanilla build range, including real terrain above a predicted void.
            for (int y = -1; y <= 0; y++)
            {
                WorldSection real = engine.acquireIfExists(WorldEngine.MAX_LOD_LAYER, region.x(), y, region.z());
                if (real == null) continue;
                try
                {
                    long[] raw = real._unsafeGetRawDataArray();
                    for (int i = 0; i < raw.length; i++)
                        if (!Mapper.isAir(raw[i])) groups[i & (COUNT - 1)] = 0;
                }
                finally { real.release(); }
            }
            if (trees != null)
            {
                for (int i = 0; i < COUNT; i++)
                    if (groups[i] != 0)
                        trees[i] = PredictionTrees.generate(layer.salt, region.x() * SIDE + i % SIDE,
                                region.z() * SIDE + i / SIDE, chunks[i], layer.store.step(), layer.density);
            }
            vertical = new AtomicIntegerArray(groups);
        }

        private static int span(int bottom, int top)
        {
            // One bit per 16-block slice for the vanilla -64..319 range.
            int lo = Math.max(-4, bottom >> 4), hi = Math.min(19, top >> 4);
            return lo > hi ? 0 : ((1 << (hi - lo + 1)) - 1) << (lo + 4);
        }

        boolean takeover(int i) { return vertical.getAndSet(i, 0) != 0; }

        int mask(long key)
        {
            if (this == MISSING) return 0;
            int level = WorldEngine.getLevel(key), half = 1 << level;
            int x = (WorldEngine.getX(key) * half * 2) & 31, z = (WorldEngine.getZ(key) * half * 2) & 31;
            int low = WorldEngine.getY(key) * (32 << level), mid = low + (16 << level);
            int lower = span(low, mid - 1), upper = span(mid, mid + (16 << level) - 1);
            if ((lower | upper) == 0) return 0;
            int result = 0;
            for (int dz = 0; dz < half * 2; dz++)
            for (int dx = 0; dx < half * 2; dx++)
            {
                int bits = vertical.get(index(x + dx, z + dz));
                if (bits == 0) continue;
                int flag = 1 << WorldSection.getChildIndex(dx >> level, 0, dz >> level);
                if ((bits & lower) != 0) result |= flag;
                if ((bits & upper) != 0) result |= flag << 4;
            }
            return level == 0 && result != 0 ? 255 : result;
        }
    }

    private record Material(Block block, ResourceKey<Biome> biome) {}

    private long material(Layer layer, Block block, ResourceKey<Biome> biome)
    {
        return materials.computeIfAbsent(new Material(block, biome), m -> {
            Holder<Biome> holder = layer.biomes.get(m.biome).orElseGet(() -> layer.biomes.listElements().findFirst().orElseThrow());
            int light = block == Blocks.LAVA ? 0xff : 15;
            return engine.getMapper().getBaseId((byte) light, m.block.defaultBlockState(), holder);
        });
    }

    public static long[] render(WorldEngine engine, WorldSection section)
    {
        long[] raw = section._unsafeGetRawDataArray();
        PredictionOverlay overlay = current;
        if (overlay == null || overlay.engine != engine) return raw;
        Layer layer = overlay.layer;
        if (layer == null) return raw;
        Tile tile = layer.tile(engine, region(section.key));
        if (tile.mask(section.key) == 0) return raw;
        long[] composite = raw.clone();
        int level = section.lvl, scale = 1 << level, startY = section.y * 32;
        int step = layer.store.step();
        for (int z = 0; z < 32; z++)
        for (int x = 0; x < 32; x++)
        {
            int bx = ((section.x * 32 + x) << level) + scale / 2;
            int bz = ((section.z * 32 + z) << level) + scale / 2;
            int chunk = index(bx >> 4, bz >> 4);
            if (tile.vertical.get(chunk) == 0) continue;
            long c = tile.chunks[chunk][((bz & 15) / step) * (16 / step) + (bx & 15) / step];
            if (c == 0) continue;
            int low = (bottom(c) >> level) - startY, high = (top(c) >> level) - startY;
            int water = (fluidTop(c) >> level) - startY;
            int roof = ceiling(c) == Integer.MAX_VALUE ? Integer.MAX_VALUE : (ceiling(c) >> level) - startY;
            int roofEnd = (127 >> level) - startY;
            int base = (z << 5) | x;
            var biome = biome(c);
            long stone = overlay.material(layer, rock(c), biome);
            for (int y = Math.max(0, low); y <= Math.min(31, water); y++)
            {
                int at = base | (y << 10);
                if (!Mapper.isAir(raw[at])) continue;
                composite[at] = y < high ? stone : y > high || (y == water && fluidTop(c) > top(c))
                        ? overlay.material(layer, fluid(c), biome) : overlay.material(layer, surface(c), biome);
            }
            for (int y = Math.max(0, roof); y <= Math.min(31, roofEnd); y++)
            {
                int at = base | (y << 10);
                if (Mapper.isAir(raw[at])) composite[at] = stone;
            }
            // Air above the predicted surface also supplies the lighting for its faces.
            for (int y = Math.max(0, water + 1); y < 32 && y < roof; y++)
            {
                int at = base | (y << 10);
                if (raw[at] == 0) composite[at] = Mapper.airWithLight(15);
            }
        }
        if (tile.trees != null) overlay.trees(layer, tile, section, composite, raw);
        return composite;
    }

    private void trees(Layer layer, Tile target, WorldSection section, long[] data, long[] raw)
    {
        int level = section.lvl, width = 2 << level;
        int cx0 = section.x * width, cz0 = section.z * width;
        // A crown can enter from a neighbouring chunk, including across a region edge.
        int margin = level < 3 ? 1 : 0;
        for (int cz = cz0 - margin; cz < cz0 + width + margin; cz++)
        for (int cx = cx0 - margin; cx < cx0 + width + margin; cx++)
        {
            int i = index(cx, cz);
            Tile source = target;
            if ((cx >> REGION_SHIFT) != (cx0 >> REGION_SHIFT) || (cz >> REGION_SHIFT) != (cz0 >> REGION_SHIFT))
                source = layer.tile(engine, new Region(cx >> REGION_SHIFT, cz >> REGION_SHIFT));
            if (source == Tile.MISSING || source.vertical.get(i) == 0) continue;
            var trees = source.trees[i];
            if (trees == null || trees.length == 0) continue;
            if (level >= 3)
            {
                // At 8-16 blocks per voxel, represent canopy cover, not giant individual trees.
                if (level == 4 && trees.length < 3) continue;
                for (var tree : trees)
                {
                    int x = (tree.x() >> level) - section.x * 32, z = (tree.z() >> level) - section.z * 32;
                    int step = layer.store.step();
                    int bx = (x << level) + (1 << (level - 1)), bz = (z << level) + (1 << (level - 1));
                    long c = target.chunks[i][(bz & 15) / step * (16 / step) + (bx & 15) / step];
                    if (c == 0 || fluidTop(c) != top(c)) continue;
                    int y = ((top(c) + Math.min(tree.height(), 1 << level)) >> level) - section.y * 32;
                    if (y < 0 || y >= 32) continue;
                    int at = WorldSection.getIndex(x, y, z);
                    if (Mapper.isAir(raw[at])) data[at] = material(layer, tree.kind().leaves, tree.biome());
                }
                continue;
            }
            for (var tree : trees) drawTree(layer, target, section, data, tree);
        }
    }

    private void drawTree(Layer layer, Tile target, WorldSection section, long[] data, PredictionTrees.Tree tree)
    {
        int level = section.lvl, y0 = section.y * 32, x0 = section.x * 32, z0 = section.z * 32;
        int top = tree.ground() + tree.height();
        int root = (tree.ground() >> level) + 1 - y0, end = (top >> level) - y0;
        if (root >= 32 || end < 0) return;
        int tx = (tree.x() >> level) - x0, tz = (tree.z() >> level) - z0;
        int crown = ((top - tree.crownDepth() + 1) >> level) - y0;
        if (tx >= 0 && tx < 32 && tz >= 0 && tz < 32)
        {
            long trunk = material(layer, tree.kind().log, tree.biome());
            for (int y = Math.max(0, root); y < Math.min(32, crown); y++)
            {
                int at = WorldSection.getIndex(tx, y, tz);
                if (Mapper.isAir(data[at])) data[at] = trunk;
            }
        }
        if (crown >= 32) return;
        long leaves = material(layer, tree.kind().leaves, tree.biome());
        for (int y = Math.max(0, crown); y <= Math.min(31, end); y++)
        {
            int depth = Math.min(tree.crownDepth() - 1, top - ((y + y0) << level));
            int radius = tree.radius(depth);
            int minX = Math.max(0, ((tree.x() - radius) >> level) - x0);
            int maxX = Math.min(31, ((tree.x() + radius) >> level) - x0);
            int minZ = Math.max(0, ((tree.z() - radius) >> level) - z0);
            int maxZ = Math.min(31, ((tree.z() + radius) >> level) - z0);
            for (int z = minZ; z <= maxZ; z++)
            for (int x = minX; x <= maxX; x++)
            {
                int dx = x - tx, dz = z - tz;
                if (level == 0 && dx * dx + dz * dz > radius * radius + 1) continue;
                int bx = (x + x0) << level, bz = (z + z0) << level;
                int chunk = index(bx >> 4, bz >> 4);
                if (target.vertical.get(chunk) == 0) continue;
                int step = layer.store.step();
                long c = target.chunks[chunk][(bz & 15) / step * (16 / step) + (bx & 15) / step];
                if (c == 0 || Math.abs(top(c) - tree.ground()) > PredictionTrees.MAX_SLOPE) continue;
                int at = WorldSection.getIndex(x, y, z);
                if (Mapper.isAir(data[at])) data[at] = leaves;
            }
        }
    }
}
//#endif
