package io.github.halfmasa.xaerobinding.feature.voxy.predict;

//#if MC == 26.3
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** World-space selection with an inclusive radius. Each intersecting 16x16 chunk is sampled once. */
public record PredictionArea(String shape, int x, int z, int rx, int rz)
{
    public static final int MAX_RADIUS = 65536;
    public static final int REGION_SHIFT = 5;
    public static final int SIDE = 1 << REGION_SHIFT;
    public static final int COUNT = SIDE * SIDE;
    private static final int BORDER = 30_000_000;

    public PredictionArea
    {
        if (rx <= 0 || rz <= 0 || rx > MAX_RADIUS || rz > MAX_RADIUS)
            throw new IllegalArgumentException("Invalid radius");
        if (Math.abs((long) x) + rx >= BORDER || Math.abs((long) z) + rz >= BORDER)
            throw new IllegalArgumentException("Outside world bounds");
        switch (shape)
        {
            case "rectangle", "ellipse" -> {}
            case "square", "diamond", "circle" -> {
                if (rx != rz) throw new IllegalArgumentException("Unequal radii");
            }
            default -> throw new IllegalArgumentException("Unknown shape");
        }
    }

    public record Region(int x, int z) {
        public long key() { return pack(x, z); }
    }

    public static long pack(int x, int z) { return ((long) x << 32) | (z & 0xffffffffL); }

    public static int index(int cx, int cz) { return (cz & (SIDE - 1)) * SIDE + (cx & (SIDE - 1)); }

    private boolean inside(long dx, long dz)
    {
        if (dx > rx || dz > rz) return false;
        return switch (shape)
        {
            case "diamond" -> dx + dz <= rx;
            case "circle" -> dx * dx + dz * dz <= (long) rx * rx;
            // Normalise before squaring to avoid overflowing long at 65536 blocks.
            case "ellipse" -> square((double) dx / rx) + square((double) dz / rz) <= Math.nextUp(1.0);
            default -> true;
        };
    }

    private static double square(double value) { return value * value; }

    private static int gap(int point, int low, int size)
    {
        return Math.max(0, Math.max(low - point, point - (low + size - 1)));
    }

    public boolean contains(int cx, int cz)
    {
        return inside(gap(x, cx << 4, 16), gap(z, cz << 4, 16));
    }

    // Count a horizontal span per chunk row instead of materializing millions of coordinates.
    public long count()
    {
        long total = 0;
        for (int cz = (z - rz) >> 4; cz <= (z + rz) >> 4; cz++)
        {
            int dz = gap(z, cz << 4, 16), lo = 0, hi = rx;
            while (lo < hi)
            {
                int mid = (lo + hi + 1) >>> 1;
                if (inside(mid, dz)) lo = mid;
                else hi = mid - 1;
            }
            total += ((x + lo) >> 4) - ((x - lo) >> 4) + 1;
        }
        return total;
    }

    public List<Region> regions()
    {
        int shift = REGION_SHIFT + 4, side = SIDE << 4;
        List<Region> result = new ArrayList<>();
        for (int az = (z - rz) >> shift; az <= (z + rz) >> shift; az++)
        for (int ax = (x - rx) >> shift; ax <= (x + rx) >> shift; ax++)
        {
            if (inside(gap(x, ax << shift, side), gap(z, az << shift, side)))
                result.add(new Region(ax, az));
        }
        result.sort(Comparator.comparingDouble(r -> square((r.x << shift) + side / 2 - x)
                + square((r.z << shift) + side / 2 - z)));
        return result;
    }
}
//#endif
