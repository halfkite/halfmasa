package io.github.halfmasa.xaerobinding.feature.voxy.predict;

//#if MC == 26.3
import java.util.ArrayList;
import java.util.List;

import static io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionArea.*;

/** The unit of storage is a region. The unit of computation is a small square inside it. */
record PredictionWork(int x, int z, int side)
{
    private static final int[] ORDER = hilbertOrder();

    private static int[] hilbertOrder()
    {
        int[] order = new int[COUNT];
        for (int d = 0; d < COUNT; d++)
        {
            int x = 0, z = 0, bits = d;
            for (int scale = 1; scale < SIDE; scale *= 2, bits >>>= 2)
            {
                int rx = (bits >> 1) & 1, rz = (bits ^ rx) & 1;
                if (rz == 0)
                {
                    int oldX = x;
                    x = rx == 0 ? z : scale - 1 - z;
                    z = rx == 0 ? oldX : scale - 1 - oldX;
                }
                x += scale * rx;
                z += scale * rz;
            }
            order[d] = index(x, z);
        }
        return order;
    }

    record Plan(List<PredictionWork> work, int cached) {}

    static Plan plan(PredictionArea area, Region region, long[][] chunks, int side)
    {
        List<PredictionWork> work = new ArrayList<>();
        int cached = 0;
        // Consecutive aligned Hilbert ranges of 4 or 16 cells form a square.
        for (int first = 0; first < COUNT; first += side * side)
        {
            int count = 0;
            for (int j = first; j < first + side * side; j++)
            {
                int slot = ORDER[j];
                int x = region.x() * SIDE + slot % SIDE, z = region.z() * SIDE + slot / SIDE;
                if (!area.contains(x, z)) continue;
                if (chunks[slot] != null) cached++;
                else count++;
            }
            if (count == 0) continue;
            if (count == side * side)
            {
                int slot = ORDER[first];
                work.add(new PredictionWork(region.x() * SIDE + (slot % SIDE & -side),
                        region.z() * SIDE + (slot / SIDE & -side), side));
                continue;
            }
            // Never sample outside the shape or regenerate a saved chunk on a partial tile.
            for (int j = first; j < first + side * side; j++)
            {
                int slot = ORDER[j];
                int x = region.x() * SIDE + slot % SIDE, z = region.z() * SIDE + slot / SIDE;
                if (chunks[slot] == null && area.contains(x, z)) work.add(new PredictionWork(x, z, 1));
            }
        }
        return new Plan(work, cached);
    }

    void sample(PredictionSampler sampler, long[][] chunks)
    {
        long[][] tile = sampler.sampleTile(x, z, side);
        for (int row = 0; row < side; row++)
            System.arraycopy(tile, row * side, chunks, index(x, z + row), side);
    }
}
//#endif
