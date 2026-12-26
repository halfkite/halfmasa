package io.github.halfmasa.xaerobinding.feature.voxy;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.XaeroWorldBinding;
import io.github.halfmasa.xaerobinding.config.Configs;
import me.cortex.voxy.common.config.ConfigBuildCtx;
import me.cortex.voxy.common.config.compressors.StorageCompressor;
import me.cortex.voxy.common.config.compressors.ZSTDCompressor;
import me.cortex.voxy.common.config.section.SectionSerializationStorage;
import me.cortex.voxy.common.config.section.SectionStorageConfig;
import me.cortex.voxy.common.config.storage.StorageBackend;
import me.cortex.voxy.common.config.storage.other.CompressionStorageAdaptor;
import me.cortex.voxy.common.config.storage.rocksdb.RocksDBStorageBackend;
import me.cortex.voxy.common.util.MemoryBuffer;
import me.cortex.voxy.common.util.ThreadLocalMemoryBuffer;
import me.cortex.voxy.common.world.SaveLoadSystem3;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.WorldSection;
import me.cortex.voxy.common.world.WorldUpdater;
import me.cortex.voxy.common.voxelization.VoxelizedSection;
import me.cortex.voxy.common.world.other.Mapper;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

/** Voxy 0.2.20-beta. Keep native mappings, write queue and database lifecycle. */
public final class VoxyCompactStorage extends SectionSerializationStorage
{
    private static final ThreadLocalMemoryBuffer SCRATCH = new ThreadLocalMemoryBuffer(BIGGEST_SERIALIZED_SECTION_SIZE);
    private static final ThreadLocal<long[]> SNAPSHOT = ThreadLocal.withInitial(() -> new long[WorldSection.SECTION_VOLUME]);

    // Full, non-emissive natural cubes only. Do not infer solid geometry from light opacity.
    private static final Set<Block> ROCKS = Set.of(Blocks.STONE, Blocks.DEEPSLATE, Blocks.TUFF,
            Blocks.DIORITE, Blocks.GRANITE, Blocks.ANDESITE, Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK,
            Blocks.NETHERRACK, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.END_STONE,
            Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.COPPER_ORE, Blocks.GOLD_ORE, Blocks.LAPIS_ORE,
            Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE, Blocks.DEEPSLATE_COAL_ORE, Blocks.DEEPSLATE_IRON_ORE,
            Blocks.DEEPSLATE_COPPER_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.DEEPSLATE_LAPIS_ORE,
            Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.DEEPSLATE_EMERALD_ORE, Blocks.NETHER_GOLD_ORE,
            Blocks.NETHER_QUARTZ_ORE);

    // The surface filter may discard these in darkness. They are not interchangeable
    // opaque cubes in the ordinary compact codec, nor evidence of an artificial room.
    private static final Set<Block> CAVE_TERRAIN = Set.of(Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE,
            Blocks.RAW_IRON_BLOCK, Blocks.RAW_COPPER_BLOCK, Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST,
            Blocks.SMOOTH_BASALT, Blocks.MOSS_BLOCK, Blocks.ROOTED_DIRT, Blocks.SCULK, Blocks.SCULK_CATALYST,
            Blocks.MAGMA_BLOCK, Blocks.OBSIDIAN);
    private static final Set<Block> CAVE_DECORATIONS = Set.of(Blocks.GLOW_LICHEN, Blocks.POINTED_DRIPSTONE,
            Blocks.AMETHYST_CLUSTER, Blocks.SMALL_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD, Blocks.LARGE_AMETHYST_BUD,
            Blocks.CAVE_VINES, Blocks.CAVE_VINES_PLANT, Blocks.SPORE_BLOSSOM, Blocks.HANGING_ROOTS,
            Blocks.BIG_DRIPLEAF, Blocks.BIG_DRIPLEAF_STEM, Blocks.SMALL_DRIPLEAF, Blocks.MOSS_CARPET,
            Blocks.SCULK_VEIN, Blocks.SEAGRASS, Blocks.TALL_SEAGRASS, Blocks.KELP, Blocks.KELP_PLANT);

    private final StorageBackend database;
    private final StorageCompressor compressor;
    // A snapshot cannot observe a write count without its matching byte totals.
    private final List<AtomicReference<Stats>> totals = IntStream.rangeClosed(0, WorldEngine.MAX_LOD_LAYER)
            .mapToObj(level -> new AtomicReference<>(Stats.EMPTY)).toList();
    private volatile Mapper mapper;
    private volatile Mapper.StateEntry[] states;
    private final VoxySurfaceFilter.Options surface;
    private volatile byte[] surfaceTypes = new byte[0];
    private long filteredChunks, filteredVoxels, filledAir;
    // Keep only an identity token, never a batch's voxel buffers. A queued block update can
    // supersede just one slice of an earlier full chunk without dropping the other slices.
    private final ConcurrentHashMap<Long, Object> pending = new ConcurrentHashMap<>();
    private static final Object[] PUBLISH_LOCKS = IntStream.range(0, Long.SIZE).mapToObj(i -> new Object()).toArray();

    public static VoxyCompactStorage open(SectionStorageConfig config, ConfigBuildCtx context, boolean surface)
    {
        if (!(config instanceof SectionSerializationStorage.Config serializer)
                || !(serializer.storage instanceof CompressionStorageAdaptor.Config compression)
                || !(compression.compressor instanceof ZSTDCompressor.Config zstd)
                || !(compression.delegate instanceof RocksDBStorageBackend.Config rocks)) return null;

        // Even if a third-party tool opens the ordinary "storage" directory, private records stay separate.
        context.pushPath(VoxyPaths.COMPACT_DATABASE);
        try
        {
            return new VoxyCompactStorage(rocks.build(context), zstd.build(context), surface);
        }
        finally
        {
            context.popPath();
        }
    }

    private VoxyCompactStorage(StorageBackend database, StorageCompressor compressor, boolean surface)
    {
        super(new CompressionStorageAdaptor(compressor, database));
        this.database = database;
        this.compressor = compressor;
        this.surface = surface ? new VoxySurfaceFilter.Options(Configs.VOXY_CAVE_DEPTH.getIntegerValue(),
                Configs.VOXY_PROTECT_PERIMETERS.getBooleanValue(), Configs.VOXY_PROTECT_BUILDS.getBooleanValue()) : null;
    }

    public boolean surfaceEnabled() { return this.surface != null; }

    synchronized long filledAir() { return this.filledAir; }

    void expectUpdate(long key, Object ticket)
    {
        this.pending.put(key, ticket);
    }

    void publishUpdate(WorldEngine engine, VoxelizedSection section, Object ticket)
    {
        long key = SectionPos.asLong(section.x, section.y, section.z);
        int stripe = (int) it.unimi.dsi.fastutil.HashCommon.mix(key) & (PUBLISH_LOCKS.length - 1);
        synchronized (PUBLISH_LOCKS[stripe])
        {
            if (this.pending.remove(key, ticket)) WorldUpdater.insertUpdate(engine, section);
        }
    }

    private static int surfaceType(Mapper.StateEntry entry)
    {
        var state = entry.state;
        Block block = state.getBlock();
        if (state.isAir()) return VoxySurfaceFilter.AIR;
        if (block == Blocks.STONE || block == Blocks.DEEPSLATE) return VoxySurfaceFilter.ROCK;
        if (ROCKS.contains(block) || CAVE_TERRAIN.contains(block)
                || block == Blocks.DIRT || block == Blocks.COARSE_DIRT || block == Blocks.GRAVEL
                || block == Blocks.SAND || block == Blocks.RED_SAND || block == Blocks.CLAY
                || block == Blocks.SANDSTONE || block == Blocks.RED_SANDSTONE || block == Blocks.BEDROCK
                || block == Blocks.GRASS_BLOCK || block == Blocks.MUD || block == Blocks.PACKED_ICE)
            return VoxySurfaceFilter.TERRAIN;
        if (block == Blocks.WATER || block == Blocks.LAVA) return VoxySurfaceFilter.FLUID;
        if (CAVE_DECORATIONS.contains(block)) return VoxySurfaceFilter.DECORATION;
        // Unknown and modded blocks remain intact. Non-opaque blocks cannot stop a sky ray.
        return state.isSolidRender() ? VoxySurfaceFilter.STRUCTURE : VoxySurfaceFilter.TRANSPARENT;
    }

    private int classifySurface(long voxel)
    {
        if (Mapper.isAir(voxel)) return VoxySurfaceFilter.AIR;
        int id = Mapper.getBlockId(voxel);
        byte[] types = this.surfaceTypes;
        if (id >= types.length) types = this.refreshSurfaceTypes(id);
        return id < types.length ? types[id] : VoxySurfaceFilter.TRANSPARENT;
    }

    private synchronized byte[] refreshSurfaceTypes(int id)
    {
        byte[] previous = this.surfaceTypes;
        if (id < previous.length) return previous;
        var entries = this.mapper.getStateEntries();
        byte[] types = java.util.Arrays.copyOf(previous, entries.length);
        for (int i = previous.length; i < entries.length; i++) types[i] = (byte) surfaceType(entries[i]);
        this.surfaceTypes = types;
        return types;
    }

    void filter(VoxySurfaceFilter filter, long[][] slices)
    {
        int changed = filter.filter(slices, this::classifySurface, this.surface);
        synchronized (this)
        {
            this.filteredChunks++;
            this.filteredVoxels += changed;
            this.filledAir += filter.filledAir();
        }
    }

    public void bind(Mapper mapper)
    {
        this.states = mapper.getStateEntries();
        this.mapper = mapper;
    }

    record Stats(long writes, long compact, long nativeBytes, long writtenBytes)
    {
        static final Stats EMPTY = new Stats(0, 0, 0, 0);

        Stats since(Stats start)
        {
            return new Stats(writes - start.writes, compact - start.compact,
                    nativeBytes - start.nativeBytes, writtenBytes - start.writtenBytes);
        }
    }

    Stats snapshot()
    {
        long writes = 0, compact = 0, original = 0, written = 0;
        for (var counter : this.totals)
        {
            Stats stats = counter.get();
            writes += stats.writes;
            compact += stats.compact;
            original += stats.nativeBytes;
            written += stats.writtenBytes;
        }
        return new Stats(writes, compact, original, written);
    }

    private int classify(long voxel)
    {
        if (Mapper.isAir(voxel)) return VoxySectionCodec.OTHER;
        int id = Mapper.getBlockId(voxel);
        // The importer may extend the mapper concurrently. getStateEntries takes Voxy's block lock.
        var entries = this.states;
        if (id >= entries.length)
        {
            entries = this.mapper.getStateEntries();
            this.states = entries;
            if (id >= entries.length) return VoxySectionCodec.OTHER;
        }
        var state = entries[id].state;
        if (state.getBlock() == Blocks.WATER && state.getFluidState().isSource()) return VoxySectionCodec.WATER;
        return ROCKS.contains(state.getBlock()) ? VoxySectionCodec.ROCK : VoxySectionCodec.OTHER;
    }

    private MemoryBuffer compressCandidate(long key, MemoryBuffer original, MemoryBuffer scratch)
    {
        ByteBuffer bytes = scratch.asByteBuffer().order(ByteOrder.nativeOrder());
        // Native levels 0..4 have high nibbles 0..4. Their inverses are unambiguous.
        bytes.putLong(~key);
        VoxySectionCodec.encodeNative(original.asByteBuffer().order(ByteOrder.nativeOrder()), bytes, this::classify);
        return this.compressor.compress(scratch.createUntrackedUnfreeableReference().subSize(bytes.position()));
    }

    /** v1 wrote every parent in native format. Unchanged terrain can bypass the entire parent update. */
    public void checkImportedParent(WorldEngine engine, long key)
    {
        if (this.mapper == null) return;
        try
        {
            MemoryBuffer scratch = SCRATCH.get().createUntrackedUnfreeableReference();
            MemoryBuffer record = this.database.getSectionData(key, scratch.createUntrackedUnfreeableReference());
            if (record == null) return;
            MemoryBuffer original = this.compressor.decompress(record);
            if (original.size < Long.BYTES) throw new IllegalArgumentException("Missing section key");
            long tag = original.asByteBuffer().order(ByteOrder.nativeOrder()).getLong();
            if (tag == ~key) return;
            if (tag != key) throw new IllegalArgumentException("Wrong section key");
            if (this.compressCandidate(key, original, scratch).size >= record.size) return;
        }
        catch (IllegalArgumentException error)
        {
            XaeroWorldBinding.LOGGER.warn("Cannot check Voxy parent {} during import, leaving record unchanged", key, error);
            return;
        }

        // Never write the inspected snapshot back. The engine may already have a newer live section.
        // Mark only its storage flag so Voxy queues a current snapshot without invalidating geometry.
        WorldSection parent = engine.acquireIfExists(key);
        if (parent == null) return;
        try
        {
            parent.markDirty();
        }
        finally
        {
            parent.release();
        }
    }

    @Override
    public void saveSection(WorldSection section)
    {
        if (this.mapper == null)
        {
            super.saveSection(section);
            return;
        }

        MemoryBuffer original = SaveLoadSystem3.serialize(section);
        MemoryBuffer scratch = SCRATCH.get().createUntrackedUnfreeableReference();
        MemoryBuffer compact = this.compressCandidate(section.key, original, scratch);
        // ZSTDCompressor reuses one output buffer per thread, including across instances.
        compact.cpyTo(scratch.address);
        MemoryBuffer nativeData = this.compressor.compress(original);
        MemoryBuffer selected = nativeData.size <= compact.size ? nativeData : scratch.subSize(compact.size);
        this.database.setSectionData(section.key, selected);
        long before = nativeData.size, after = selected.size;
        this.totals.get(section.lvl).updateAndGet(stats -> new Stats(stats.writes + 1,
                stats.compact + (after < before ? 1 : 0), stats.nativeBytes + before, stats.writtenBytes + after));
    }

    @Override
    public void close()
    {
        super.close();
        if (this.surfaceEnabled()) XaeroWorldBinding.LOGGER.info(
                "Voxy surface: {} column runs, {} simplified voxels, {} air voxels filled",
                this.filteredChunks, this.filteredVoxels, this.filledAir);
        for (int level = 0; level < this.totals.size(); level++)
        {
            Stats stats = this.totals.get(level).get();
            if (stats.writes > 0) XaeroWorldBinding.LOGGER.info(
                    "Voxy L{}: {} writes, Zstd payload bytes: native={}, written={}, compact={}",
                    level, stats.writes, stats.nativeBytes, stats.writtenBytes, stats.compact);
        }
    }

    @Override
    public int loadSection(WorldSection section)
    {
        try
        {
            MemoryBuffer stored = this.database.getSectionData(section.key, SCRATCH.get().createUntrackedUnfreeableReference());
            if (stored == null) return 1;
            MemoryBuffer payload = this.compressor.decompress(stored);
            ByteBuffer bytes = payload.asByteBuffer().order(ByteOrder.nativeOrder());
            if (bytes.remaining() < Long.BYTES) throw new IllegalArgumentException("Missing section key");
            long key = bytes.getLong();
            if (key == section.key)
            {
                validateNative(bytes);
                return SaveLoadSystem3.deserialize(section, payload) ? 0 : -1;
            }
            if (key != ~section.key) throw new IllegalArgumentException("Wrong section key");

            long[] data = SNAPSHOT.get();
            if (section.lvl == 0)
            {
                VoxySectionCodec.decode(bytes, data);
                int occupied = 0;
                for (long value : data) occupied += Mapper.isNotAirInt(value);
                section.addNonEmptyBlockCount(occupied - section.getNonEmptyBlockCount());
                section.updateLvl0State();
            }
            else
            {
                section._unsafeSetNonEmptyChildren(VoxySectionCodec.decodeParent(bytes, data));
            }
            System.arraycopy(data, 0, section._unsafeGetRawDataArray(), 0, data.length);
            return 0;
        }
        catch (IllegalArgumentException e)
        {
            // Keep the stored record for diagnosis. Voxy can repopulate a missing cache entry on ingestion.
            XaeroWorldBinding.LOGGER.warn("Invalid HalfMasa Voxy cache entry {}, skipping this section", section.key, e);
            return 1;
        }
    }

    // Voxy's native decoder directly addresses off-heap memory using each unsigned short index.
    private static void validateNative(ByteBuffer bytes)
    {
        int indices = WorldSection.SECTION_VOLUME * Short.BYTES;
        if (bytes.remaining() < Long.BYTES + indices) throw new IllegalArgumentException("Truncated native section");
        int count = (int) (bytes.getLong() & 0xffff);
        if (count == 0 || count > WorldSection.SECTION_VOLUME || bytes.remaining() != indices + count * Long.BYTES)
            throw new IllegalArgumentException("Invalid native palette size");
        for (int i = 0; i < WorldSection.SECTION_VOLUME; i++)
        {
            if (Short.toUnsignedInt(bytes.getShort()) >= count) throw new IllegalArgumentException("Invalid native index");
        }
    }
}
//#endif
