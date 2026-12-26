package io.github.halfmasa.xaerobinding.feature.voxy.predict;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.mixin.voxy.PredictClimate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static net.minecraft.world.level.biome.Biomes.*;

/** One worker's seed and noise state. No Level, loaded chunks or region storage are involved. */
public final class PredictionSampler
{
    // The column format stores four inclusive Y values, then a stable biome index.
    // Zero in the roof field means open sky. The all-zero column represents the void.
    private static final int MIN_Y = -64, MAX_Y = 319, BITS = 9, MASK = (1 << BITS) - 1;
    private static final int BIOME_SHIFT = BITS * 4;
    private static final List<ResourceKey<Biome>> PALETTE = List.of(
            THE_VOID, PLAINS, SUNFLOWER_PLAINS, SNOWY_PLAINS, ICE_SPIKES, DESERT, SWAMP, MANGROVE_SWAMP,
            FOREST, FLOWER_FOREST, BIRCH_FOREST, DAPPLED_FOREST, DARK_FOREST, PALE_GARDEN,
            OLD_GROWTH_BIRCH_FOREST, OLD_GROWTH_PINE_TAIGA, OLD_GROWTH_SPRUCE_TAIGA, TAIGA, SNOWY_TAIGA,
            SAVANNA, SAVANNA_PLATEAU, WINDSWEPT_HILLS, WINDSWEPT_GRAVELLY_HILLS, WINDSWEPT_FOREST,
            WINDSWEPT_SAVANNA, JUNGLE, SPARSE_JUNGLE, BAMBOO_JUNGLE, BADLANDS, ERODED_BADLANDS,
            WOODED_BADLANDS, MEADOW, CHERRY_GROVE, GROVE, SNOWY_SLOPES, FROZEN_PEAKS, JAGGED_PEAKS,
            STONY_PEAKS, RIVER, FROZEN_RIVER, BEACH, SNOWY_BEACH, STONY_SHORE, WARM_OCEAN,
            LUKEWARM_OCEAN, DEEP_LUKEWARM_OCEAN, OCEAN, DEEP_OCEAN, COLD_OCEAN, DEEP_COLD_OCEAN,
            FROZEN_OCEAN, DEEP_FROZEN_OCEAN, MUSHROOM_FIELDS, DRIPSTONE_CAVES, LUSH_CAVES, DEEP_DARK,
            SULFUR_CAVES, NETHER_WASTES, WARPED_FOREST, CRIMSON_FOREST, SOUL_SAND_VALLEY, BASALT_DELTAS,
            THE_END, END_HIGHLANDS, END_MIDLANDS, SMALL_END_ISLANDS, END_BARRENS);
    private static final Map<ResourceKey<Biome>, Integer> BIOME_IDS = IntStream.range(0, PALETTE.size()).boxed()
            .collect(Collectors.toUnmodifiableMap(PALETTE::get, i -> i));
    private static final ContextMap NO_STRUCTURES = ContextMap.builder().set(Beardifier.CONTEXT_KEY, Beardifier.EMPTY).build();

    // Lazy JVM class initialization keeps the large vanilla lookup off the login/render path.
    private static final class Vanilla
    {
        static final HolderLookup.Provider LOOKUP = VanillaRegistries.createWorldLookup();
        static final WorldDimensions DIMENSIONS = WorldPresets.createNormalWorldDimensions(LOOKUP);
    }

    private final RandomState random;
    private final DensityFunction density;
    private final BiomeSource source;
    private final ThreadLocal<?> lastBiome;
    private final int step, minY, height, sea;
    private final boolean end, nether;

    public static PredictionSampler create(long seed, String dimension, int step)
    {
        if (step != 2 && step != 4 && step != 8) throw new IllegalArgumentException("Invalid sample spacing " + step);
        ResourceKey<LevelStem> key = switch (dimension)
        {
            case "overworld" -> LevelStem.OVERWORLD;
            case "nether" -> LevelStem.NETHER;
            case "end" -> LevelStem.END;
            default -> throw new IllegalArgumentException("Unknown prediction dimension " + dimension);
        };
        return new PredictionSampler(seed, key, step);
    }

    private PredictionSampler(long seed, ResourceKey<LevelStem> key, int step)
    {
        var stem = Vanilla.DIMENSIONS.get(key).orElseThrow();
        if (!(stem.generator() instanceof NoiseBasedChunkGenerator generator))
            throw new IllegalArgumentException("Unsupported terrain generator for " + key.identifier());
        var settings = generator.generatorSettings().value();
        this.random = RandomState.create(Vanilla.LOOKUP.lookupOrThrow(Registries.NOISE), seed, settings);
        this.density = settings.noiseRouter().finalDensity();
        this.source = generator.getBiomeSource();
        this.minY = generator.getMinY();
        this.height = generator.getGenDepth();
        this.sea = generator.getSeaLevel() - 1;
        this.step = step;
        this.end = key == LevelStem.END;
        this.nether = key == LevelStem.NETHER;
        this.lastBiome = end ? null : biomeCache(nether);
        if (minY < MIN_Y || minY + height - 1 > MAX_Y)
            throw new IllegalArgumentException("Unsupported prediction height range");
    }

    private static ThreadLocal<?> biomeCache(boolean nether)
    {
        var parameters = Vanilla.LOOKUP.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getOrThrow(nether ? MultiNoiseBiomeSourceParameterLists.NETHER : MultiNoiseBiomeSourceParameterLists.OVERWORLD)
                .value().parameters();
        // Standalone sampler tests also run on untransformed vanilla classes.
        if (!(parameters instanceof PredictClimate.Parameters access)) return null;
        return ((PredictClimate.Tree) (Object) access.halfmasa$index()).halfmasa$lastResult();
    }

    public long[] sample(int chunkX, int chunkZ)
    {
        return sampleTile(chunkX, chunkZ, 1)[0];
    }

    /** Adjacent chunks share one density context. Output stays in the original per-chunk format. */
    long[][] sampleTile(int chunkX, int chunkZ, int side)
    {
        int width = 16 / step;
        int x0 = Math.multiplyExact(chunkX, 16) + step / 2;
        int z0 = Math.multiplyExact(chunkZ, 16) + step / 2;
        int span = side * width;
        var chunks = new long[side * side][width * width];
        var pool = random.acquireDensityBufferPool();
        try
        {
            var context = SamplerContext.builder().setUserFields(NO_STRUCTURES).useBufferArena(pool).enableCaches().build();
            // Search the overworld from the sky down through shallow water. Only
            // evaluate the lower band if some columns have no solid surface yet.
            int split = end || nether ? minY : Math.clamp(Math.floorDiv(sea, 16) * 16, minY, minY + height - 1);
            var upper = new DensityVolume(span, minY + height - split, span, x0, split, z0, step, 1, step);
            boolean missing = fill(upper, context, chunks, side);
            if (missing && split > minY)
                fill(new DensityVolume(span, split - minY, span, x0, minY, z0, step, 1, step),
                        context, chunks, side);
            // Climate.RTree resolves ties using the last lookup on the calling thread.
            // Resolve in chunk order after both bands, clearing only this worker's
            // predictor cache so previous work and tile size cannot affect the edge.
            var resolver = source.createResolver(random.createClimateSampler(context));
            for (int i = 0; i < chunks.length; i++)
            {
                if (lastBiome != null) lastBiome.remove();
                long[] chunk = chunks[i];
                int bx = x0 + (i % side) * 16, bz = z0 + (i / side) * 16;
                for (int j = 0; j < chunk.length; j++)
                {
                    if (chunk[j] == 0) continue;
                    var key = resolver.getNoiseBiome(QuartPos.fromBlock(bx + (j % width) * step),
                            QuartPos.fromBlock(top(chunk[j])), QuartPos.fromBlock(bz + (j / width) * step))
                            .unwrapKey().orElseThrow();
                    int biome = BIOME_IDS.getOrDefault(key, BIOME_IDS.get(nether ? NETHER_WASTES : end ? THE_END : PLAINS));
                    chunk[j] |= (long) biome << BIOME_SHIFT;
                }
            }
            return chunks;
        }
        finally
        {
            random.releaseDensityBufferPool(pool);
        }
    }

    private boolean fill(DensityVolume volume, SamplerContext context, long[][] chunks, int side)
    {
        boolean missing = false;
        int width = 16 / step;
        try (var buffer = random.samplersWithContext(context).get(density).sampleVolume(volume))
        {
            for (int z = 0; z < volume.sizeZ(); z++)
            for (int x = 0; x < volume.sizeX(); x++)
            {
                long[] chunk = chunks[(z / width) * side + x / width];
                int slot = (z % width) * width + x % width;
                if (chunk[slot] == 0)
                {
                    chunk[slot] = column(volume, buffer, x, z);
                    missing |= chunk[slot] == 0;
                }
            }
        }
        return missing;
    }

    private long column(DensityVolume volume, DensityBuffer buffer, int x, int z)
    {
        int floor = 0, top = volume.sizeY() - 1, roof = Integer.MAX_VALUE;
        if (nether)
        {
            // Looking down from the Nether roof would only see rock. Keep the tallest
            // open span above lava, then trace the lava down to its solid bed.
            int best = 0, y = height - 1;
            while (y + minY > sea)
            {
                if (buffer.get(volume.indexUnchecked(x, y, z)) > 0) { y--; continue; }
                int high = y;
                while (y + minY > sea && buffer.get(volume.indexUnchecked(x, y, z)) <= 0) y--;
                if (high - y > best)
                {
                    best = high - y;
                    top = y;
                    if (high + 1 < height) roof = high + 1 + minY;
                }
            }
        }
        while (top >= 0 && buffer.get(volume.indexUnchecked(x, top, z)) <= 0) top--;
        if (top < 0) return 0;
        if (end)
        {
            while (floor < top && buffer.get(volume.indexUnchecked(x, floor, z)) <= 0) floor++;
        }
        int solid = volume.blockY(top);
        int liquid = end ? solid : Math.max(solid, sea);
        return encode(minY + floor) | encode(solid) << BITS | encode(liquid) << (BITS * 2)
                | encode(roof) << (BITS * 3);
    }

    private static long encode(int y) { return y == Integer.MAX_VALUE ? 0 : y - MIN_Y + 1; }
    private static int unpack(long value, int shift) { return ((int) (value >>> shift) & MASK) + MIN_Y - 1; }

    public static int bottom(long column) { return unpack(column, 0); }
    public static int top(long column) { return unpack(column, BITS); }
    public static int fluidTop(long column) { return unpack(column, BITS * 2); }
    public static int ceiling(long column)
    {
        int y = unpack(column, BITS * 3);
        return y < MIN_Y ? Integer.MAX_VALUE : y;
    }

    public static boolean valid(long column)
    {
        if (column == 0) return true;
        int floor = bottom(column), top = top(column), fluid = fluidTop(column), roof = ceiling(column);
        return (column >>> BIOME_SHIFT) < PALETTE.size() && MIN_Y <= floor && floor <= top && top <= fluid
                && fluid <= MAX_Y && (roof == Integer.MAX_VALUE || (roof > fluid && roof <= 127));
    }

    public static ResourceKey<Biome> biome(long column) { return PALETTE.get((int) (column >>> BIOME_SHIFT)); }

    public static Block rock(long column)
    {
        if (column == 0) return Blocks.AIR;
        var biome = biome(column);
        if (biome == NETHER_WASTES || biome == BASALT_DELTAS || biome == SOUL_SAND_VALLEY ||
                biome == WARPED_FOREST || biome == CRIMSON_FOREST) return Blocks.NETHERRACK;
        if (biome == THE_END || biome == END_HIGHLANDS || biome == END_MIDLANDS ||
                biome == SMALL_END_ISLANDS || biome == END_BARRENS) return Blocks.END_STONE;
        return Blocks.STONE;
    }

    public static Block fluid(long column)
    {
        if (fluidTop(column) == top(column)) return Blocks.AIR;
        return rock(column) == Blocks.NETHERRACK ? Blocks.LAVA : Blocks.WATER;
    }

    public static Block surface(long column)
    {
        var biome = biome(column);
        if (biome == BASALT_DELTAS) return Blocks.BASALT;
        if (biome == SOUL_SAND_VALLEY) return Blocks.SOUL_SAND;
        if (biome == WARPED_FOREST) return Blocks.WARPED_NYLIUM;
        if (biome == CRIMSON_FOREST) return Blocks.CRIMSON_NYLIUM;
        Block base = rock(column);
        if (base != Blocks.STONE) return base;
        if (biome == STONY_PEAKS || biome == STONY_SHORE || biome == WINDSWEPT_HILLS) return Blocks.STONE;
        if (biome == DESERT || biome == BEACH || biome == WARM_OCEAN || biome == LUKEWARM_OCEAN ||
                biome == DEEP_LUKEWARM_OCEAN) return Blocks.SAND;
        if (biome == BADLANDS || biome == ERODED_BADLANDS || biome == WOODED_BADLANDS) return Blocks.RED_SAND;
        if (biome == WINDSWEPT_GRAVELLY_HILLS || fluidTop(column) > top(column)) return Blocks.GRAVEL;
        if (biome == SNOWY_PLAINS || biome == SNOWY_BEACH || biome == SNOWY_TAIGA || biome == ICE_SPIKES ||
                biome == JAGGED_PEAKS || biome == FROZEN_PEAKS || biome == SNOWY_SLOPES || biome == GROVE)
            return Blocks.SNOW_BLOCK;
        if (biome == MUSHROOM_FIELDS) return Blocks.MYCELIUM;
        if (biome == OLD_GROWTH_PINE_TAIGA || biome == OLD_GROWTH_SPRUCE_TAIGA) return Blocks.PODZOL;
        if (biome == MANGROVE_SWAMP) return Blocks.MUD;
        return Blocks.GRASS_BLOCK;
    }
}
//#endif
