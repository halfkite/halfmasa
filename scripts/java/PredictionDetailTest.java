package io.github.halfmasa.xaerobinding.feature.voxy.predict;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionArea.*;
import static io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionTrees.*;

/** Run on the 26.3 client classpath alongside PredictionCacheTest. */
public final class PredictionDetailTest
{
    private static void check(boolean ok, String message)
    {
        if (!ok) throw new AssertionError(message);
    }

    private static void plan(PredictionArea area, int side)
    {
        var seen = new HashSet<Long>();
        int batched = 0;
        for (Region region : area.regions())
        {
            long[][] chunks = new long[COUNT][];
            int cached = 0;
            for (int i = 0; i < COUNT; i += 41)
            {
                int x = region.x() * SIDE + i % SIDE, z = region.z() * SIDE + i / SIDE;
                chunks[i] = new long[0];
                if (area.contains(x,z))
                {
                    seen.add(pack(x,z));
                    cached++;
                }
            }
            var plan = PredictionWork.plan(area,region,chunks,side);
            check(plan.cached() == cached, "cached count");
            for (var tile : plan.work())
            {
                if (tile.side() == side) batched++;
                else check(tile.side() == 1, "partial tile");
                for (int z = tile.z(); z < tile.z() + tile.side(); z++)
                for (int x = tile.x(); x < tile.x() + tile.side(); x++)
                {
                    check((x >> REGION_SHIFT) == region.x() && (z >> REGION_SHIFT) == region.z(), "region boundary");
                    check(area.contains(x,z) && seen.add(pack(x,z)), "duplicate or out of bounds");
                }
            }
        }
        check(seen.size() == area.count() && batched > 0, "incomplete " + area);
    }

    private static long[] ground(int biome, int height, int fluid)
    {
        long[] columns = new long[16];
        Arrays.fill(columns, 1L | ((height + 65L) << 9) | ((fluid + 65L) << 18) | ((long) biome << 36));
        return columns;
    }

    private static void placement()
    {
        long[] forest = ground(10,70,70);
        Tree[] trees = generate(123,-32,31,forest,4,100);
        check(trees.length > 0 && Arrays.stream(trees).allMatch(t -> t.kind() == Kind.BIRCH
                && t.ground() == 70 && t.x() >> 4 == -32 && t.z() >> 4 == 31), "birch placement");
        check(Arrays.equals(trees,generate(123,-32,31,forest,4,100)), "unstable trees");
        check(!Arrays.equals(trees,generate(124,-32,31,forest,4,100)), "seed ignored");
        check(List.of(generate(123,-32,31,forest,4,200)).containsAll(List.of(trees)), "density moved trees");
        check(generate(123,0,0,forest,8,100).length == 0 && generate(123,0,0,forest,4,0).length == 0, "disabled");
        for (long[] invalid : new long[][] {new long[16], ground(5,70,70), ground(10,60,62), ground(10,318,318)})
            check(generate(123,1,-1,invalid,4,200).length == 0, "invalid planting site");
        long[] steep = ground(10,90,90);
        for (int i = 0; i < 16; i += 2) steep[i] = forest[i];
        check(generate(123,1,-1,steep,4,200).length == 0, "steep slope");
    }

    public static void main(String[] args)
    {
        for (var shape : List.of("square","rectangle","circle","ellipse","diamond"))
            for (int side : new int[]{2,4})
                plan(new PredictionArea(shape,-513,3,561,shape.equals("ellipse") || shape.equals("rectangle") ? 313 : 561),side);
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        placement();
        for (var dimension : List.of("overworld","nether","end"))
        for (int step : new int[]{2,4,8})
        {
            var sampler = PredictionSampler.create(123,dimension,step);
            int side = step == 8 || (step == 4 && dimension.equals("nether")) ? 4 : 2;
            long[][] chunks = new long[COUNT][];
            new PredictionWork(-32,28,side).sample(sampler,chunks);
            for (int x = -32; x < -32 + side; x++)
            for (int z = 28; z < 28 + side; z++)
                check(Arrays.equals(chunks[index(x,z)],sampler.sample(x,z)), "tile mismatch " + dimension + " " + step);
        }
        System.out.println("PASS prediction work, trees and sampling");
    }
}
