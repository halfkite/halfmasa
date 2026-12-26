import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionSampler;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.util.Arrays;
import java.util.stream.IntStream;

import static io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionSampler.*;

/** Run with the 26.3 client and its vanilla libraries on the classpath. No saved world is required. */
public final class VoxyPredictionSamplerTest
{
    private static final long SEED = 123L;

    private static void check(boolean ok, String reason)
    {
        if (!ok) throw new AssertionError(reason);
    }

    /** Compare our strided density grid against Minecraft's separate single-column API. */
    private static void checkOverworld()
    {
        var lookup = VanillaRegistries.createWorldLookup();
        var generator = (NoiseBasedChunkGenerator) WorldPresets.createNormalWorldDimensions(lookup)
                .get(LevelStem.OVERWORLD).orElseThrow().generator();
        var heights = LevelHeightAccessor.create(generator.getMinY(), generator.getGenDepth());
        var random = RandomState.create(lookup.lookupOrThrow(Registries.NOISE), SEED, generator.generatorSettings().value());
        for (int step : new int[]{2, 4, 8})
        {
            var sampler = create(SEED, "overworld", step);
            int width = 16 / step, checked = 0, matches = 0;
            int wet = 0, dry = 0;
            for (int i = -6; i < 6; i++)
            {
                int cx = i * 11, cz = 31 * i + 3;
                var grid = sampler.sample(cx, cz);
                check(grid.length == width * width, "Invalid sample count");
                for (int j = 0; j < grid.length; j++)
                {
                    long column = grid[j];
                    check(column != 0 && valid(column) && ceiling(column) == Integer.MAX_VALUE, "Overworld column");
                    check(rock(column) == Blocks.STONE && surface(column) != Blocks.AIR, "Overworld palette");
                    check(bottom(column) == generator.getMinY(), "Unexpected terrain floor");
                    if (top(column) < fluidTop(column))
                    {
                        check(fluid(column) == Blocks.WATER && fluidTop(column) == generator.getSeaLevel() - 1, "Water level");
                        wet++;
                    }
                    else
                    {
                        check(fluid(column) == Blocks.AIR, "Unexpected liquid");
                        dry++;
                    }
                    if (j != 0 && j != grid.length - 1 && j != width - 1) continue;
                    int x = cx * 16 + j % width * step + step / 2;
                    int z = cz * 16 + j / width * step + step / 2;
                    var actual = generator.getBaseColumn(x, z, heights, random);
                    int y = heights.getMaxY();
                    while (y >= heights.getMinY() && (actual.getBlock(y).isAir() || !actual.getBlock(y).getFluidState().isEmpty())) y--;
                    checked++;
                    if (Math.abs(top(column) - y) <= 1) matches++;
                }
            }
            System.out.println("Overworld step " + step + " wet=" + wet + " dry=" + dry + " height matches=" + matches + "/" + checked);
            check(wet > 0 && dry > 0 && matches >= checked * 9 / 10, "Water or terrain missing");
        }
    }

    private static void checkOtherDimensions()
    {
        PredictionSampler hell = create(SEED, "nether", 4);
        int lava = 0, gaps = 0;
        for (int i = -12; i <= 12; i++)
        for (long column : hell.sample(i, -i))
        {
            check(valid(column) && rock(column) == Blocks.NETHERRACK, "Nether material");
            check(bottom(column) == 0 && top(column) < 128, "Nether height");
            if (ceiling(column) < 128) gaps++;
            if (fluid(column) == Blocks.LAVA) lava++;
        }
        System.out.println("Nether gaps=" + gaps + " lava=" + lava);
        check(gaps > 0 && lava > 0, "No Nether interior");
        PredictionSampler end = create(SEED, "end", 4);
        for (long column : end.sample(0, 0))
        {
            check(valid(column) && rock(column) == Blocks.END_STONE && bottom(column) > 0, "End island");
            check(fluid(column) == Blocks.AIR && ceiling(column) == Integer.MAX_VALUE, "End void filled");
        }
        check(Arrays.stream(end.sample(32, 0)).allMatch(c -> c == 0 && valid(c)), "End void");
    }

    private static void checkSeedIsolation()
    {
        long[] a = create(SEED, "overworld", 4).sample(-1024, 300);
        long[] b = create(Long.MIN_VALUE, "overworld", 4).sample(-1024, 300);
        check(!Arrays.equals(a, b), "Seed ignored");
        IntStream.range(0, 8).parallel().forEach(i -> {
            boolean first = i % 2 == 0;
            var sampler = create(first ? SEED : Long.MIN_VALUE, "overworld", 4);
            sampler.sample(0, -1);
            check(Arrays.equals(first ? a : b, sampler.sample(-1024, 300)), "Worker interference");
        });
        check(!valid(-1L) && !valid(1L) && !valid(a[0] | Long.MIN_VALUE), "Malformed record accepted");
    }

    public static void main(String[] args)
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        checkOverworld();
        checkOtherDimensions();
        checkSeedIsolation();
        System.out.println("VoxyPredictionSampler OK");
    }
}
