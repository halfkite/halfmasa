package io.github.halfmasa.xaerobinding.feature.voxy;

//#if MC == 26.3
import java.util.Arrays;
import java.util.function.LongToIntFunction;

/** One contiguous vertical run of Minecraft sections, ordered from bottom to top. */
public final class VoxySurfaceFilter
{
    public static final int AIR = 0, TERRAIN = 1, ROCK = 2, FLUID = 3, STRUCTURE = 4, TRANSPARENT = 5, DECORATION = 6;
    private static final int EDGE = 16, PLANE = EDGE * EDGE, SECTION = PLANE * EDGE;
    private static final int SKY_SHIFT = 56;
    private static final long WITHOUT_LIGHT = ~(0xffL << SKY_SHIFT);
    // Require an 8x8 level floor with six blocks of headroom. Smaller rooms can be
    // protected from their walls up to half the width of this footprint.
    private static final int WIDE = EDGE / 2, HEADROOM = 6, BUILD_REACH = WIDE / 2;
    private static final int INTERIOR = 0, OPEN = 1, PRESERVE = 2;
    private byte[] kind = new byte[0], mark = new byte[0];
    private int[] queue = new int[0];
    private final int[] openRows = new int[EDGE], protectedRows = new int[EDGE];
    private int end, size, filledAir;

    public record Options(int depth, boolean protectPerimeters, boolean protectBuilds) {}

    public int filledAir() { return filledAir; }

    /**
     * Only edits the private L0 copies. A missing vertical neighbour starts a separate run.
     * A side boundary is not evidence of exposure. Preserve solid walls facing the unknown
     * neighbour, but apply the same visibility test to openings on both sides of a seam.
     */
    public int filter(long[][] slices, LongToIntFunction classify, Options options)
    {
        filledAir = 0;
        size = Math.multiplyExact(slices.length, SECTION);
        if (size == 0) return 0;
        if (kind.length < size)
        {
            kind = new byte[size];
            mark = new byte[size];
            queue = new int[size];
        }
        else Arrays.fill(mark, 0, size, (byte) INTERIOR);
        end = 0;
        long fill = 0;
        for (int s = 0; s < slices.length; s++)
        {
            long[] data = slices[s];
            for (int j = 0; j < SECTION; j++)
            {
                long voxel = data[j];
                int type = classify.applyAsInt(voxel);
                kind[s * SECTION + j] = (byte) type;
                if (type == ROCK && fill == 0) fill = voxel & WITHOUT_LIGHT;
            }
        }
        if (fill == 0) return 0;

        // Trace every column, including dark air below glass and the complete water column.
        // Sky light is positive evidence only. Missing SkyLight in an imported chunk is common.
        for (int col = 0; col < PLANE; col++)
        {
            boolean sky = true;
            for (int i = size - PLANE + col; i >= 0; i -= PLANE)
            {
                int type = kind[i];
                if (passable(type))
                {
                    if (sky || ((slices[i / SECTION][i % SECTION] >>> SKY_SHIFT) & 15) != 0) open(i);
                }
                else
                {
                    if (sky || type == STRUCTURE || type == TRANSPARENT || boundary(i)) mark[i] = PRESERVE;
                    if (type == TRANSPARENT) visitNeighbours(i, false);
                    else sky = false;
                }
            }
        }

        spreadFrom(0, options.depth);
        if (options.protectBuilds)
        {
            // Keep the visible cells, but allow the independently bounded room search
            // to cross them even when cave depth is shorter than BUILD_REACH.
            while (end > 0) mark[queue[--end]] = PRESERVE;
            for (int i = 0; i < size; i++)
                if (kind[i] == STRUCTURE || kind[i] == TRANSPARENT) visitNeighbours(i, true);
            spreadFrom(0, BUILD_REACH - 1);
        }

        // Partial updates can start mid-shaft. Keep its vertical opening, without
        // using it as an entrance into every connected horizontal gallery.
        int local = end;
        for (int col = 0; col < PLANE; col++)
        {
            for (int i = col; i < size && passable(kind[i]); i += PLANE)
                if (mark[i] == INTERIOR) open(i);
        }
        if (options.protectPerimeters)
        {
            for (int layer = PLANE; layer <= size - HEADROOM * PLANE; layer += PLANE)
                protectClearings(layer);
        }
        spreadFrom(local, 0);

        int changed = 0;
        for (int i = 0; i < size; i++)
        {
            if (mark[i] != INTERIOR) continue;
            long[] data = slices[i / SECTION];
            if (data[i % SECTION] != fill)
            {
                data[i % SECTION] = fill;
                if (kind[i] == AIR) filledAir++;
                changed++;
            }
        }
        return changed;
    }

    private static boolean passable(int type)
    {
        return type == AIR || type == FLUID || type == DECORATION;
    }

    // A footprint protects exactly the columns above its floor. A doorway, side tunnel,
    // underground lake or single wide layer must not grant protection to a whole cave.
    private void protectClearings(int base)
    {
        int rows = 0;
        for (int z = 0; z < EDGE; z++)
        {
            int row = 0;
            for (int x = 0; x < EDGE; x++)
            {
                int i = base + z * EDGE + x;
                if (kind[i] != AIR || passable(kind[i - PLANE]) || kind[i - PLANE] == TRANSPARENT) continue;
                int height = 1;
                while (height < HEADROOM && kind[i + height * PLANE] == AIR) height++;
                if (height < HEADROOM) continue;
                row |= 1 << x;
            }
            openRows[z] = row;
            if (row != 0) rows++;
        }
        if (rows < WIDE) return;
        Arrays.fill(protectedRows, 0);
        for (int z = 0; z <= EDGE - WIDE; z++)
        {
            int columns = openRows[z];
            for (int n = 1; n < WIDE && columns != 0; n++) columns &= openRows[z + n];
            // Consecutive runs of WIDE == 8 clear bits, then expand each start back to a full row.
            for (int step = 1; step < WIDE; step <<= 1) columns &= columns >>> step;
            if (columns == 0) continue;
            for (int step = 1; step < WIDE; step <<= 1) columns |= columns << step;
            for (int n = 0; n < WIDE; n++) protectedRows[z + n] |= columns;
        }
        for (int z = 0; z < EDGE; z++)
        {
            for (int row = protectedRows[z]; row != 0; row &= row - 1)
            {
                int i = base + z * EDGE + Integer.numberOfTrailingZeros(row);
                for (; i < size && kind[i] == AIR; i += PLANE)
                    if (mark[i] == INTERIOR) open(i);
            }
        }
    }

    private static boolean side(int i)
    {
        int x = i & 15, z = (i >> 4) & 15;
        return x == 0 || x == EDGE - 1 || z == 0 || z == EDGE - 1;
    }

    private boolean boundary(int i)
    {
        return i < PLANE || i >= size - PLANE || side(i);
    }

    private void open(int i)
    {
        mark[i] = OPEN;
        queue[end++] = i;
    }

    // Multi-source six-neighbour BFS. The last layer still retains its solid skin.
    private void spreadFrom(int head, int depth)
    {
        while (head < end)
        {
            int stop = end;
            while (head < stop) visitNeighbours(queue[head++], depth > 0);
            depth--;
        }
    }

    private void visitNeighbours(int i, boolean spread)
    {
        if (i >= PLANE) visit(i - PLANE, spread);
        if (i + PLANE < size) visit(i + PLANE, spread);
        if ((i & 15) != 0) visit(i - 1, spread);
        if ((i & 15) != 15) visit(i + 1, spread);
        if ((i & 255) >= EDGE) visit(i - EDGE, spread);
        if ((i & 255) < PLANE - EDGE) visit(i + EDGE, spread);
    }

    private void visit(int i, boolean spread)
    {
        if (!passable(kind[i])) mark[i] = PRESERVE;
        else if (spread && mark[i] != OPEN) open(i);
    }
}
//#endif
