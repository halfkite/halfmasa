import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionArea;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Standalone JDK regression. Compile alongside PredictionArea.java. */
public final class PredictionAreaTest
{
    private static final List<String> SHAPES = List.of("circle", "square", "rectangle", "ellipse", "diamond");

    private static void check(boolean condition, String message)
    {
        if (!condition) throw new AssertionError(message);
    }

    private static void reject(String shape, int x, int z, int rx, int rz)
    {
        try
        {
            throw new AssertionError("Accepted invalid area " + new PredictionArea(shape, x, z, rx, rz));
        }
        catch (IllegalArgumentException expected) { /* Constructor refused the invalid selection. */ }
    }

    // Independent block-by-block oracle. Only called for small radii so exact integer products fit.
    private static Set<Long> blocks(PredictionArea area)
    {
        Set<Long> chunks = new HashSet<>();
        long rx = area.rx(), rz = area.rz();
        for (int dz = -area.rz(); dz <= rz; dz++)
        for (int dx = -area.rx(); dx <= rx; dx++)
        {
            boolean hit = switch (area.shape())
            {
                case "circle", "ellipse" -> dx * dx * rz * rz + dz * dz * rx * rx <= rx * rx * rz * rz;
                case "diamond" -> Math.abs(dx) + Math.abs(dz) <= rx;
                case "square", "rectangle" -> true;
                default -> throw new AssertionError(area);
            };
            if (hit) chunks.add(PredictionArea.pack(Math.floorDiv(area.x() + dx, 16), Math.floorDiv(area.z() + dz, 16)));
        }
        return chunks;
    }

    private static void verify(PredictionArea area)
    {
        Set<Long> remaining = blocks(area);
        check(area.count() == remaining.size(), "Count disagrees with block oracle " + area);
        Set<Long> seen = new HashSet<>();
        long previous = -1, count = 0;
        for (var region : area.regions())
        {
            long dx = region.x() * 512L + 256 - area.x(), dz = region.z() * 512L + 256 - area.z();
            long distance = dx * dx + dz * dz;
            check(distance >= previous, "Region centers out of distance order");
            previous = distance;
            check(seen.add(region.key()), "Duplicate region key");
            long before = count;
            for (int slot = 0; slot < 1024; slot++)
            {
                int cx = region.x() * 32 + slot % 32, cz = region.z() * 32 + slot / 32;
                check(PredictionArea.index(cx, cz) == slot, "Wrong region slot for chunk");
                if (!area.contains(cx, cz)) continue;
                if (!remaining.remove(PredictionArea.pack(cx, cz)))
                    throw new AssertionError("Extra or duplicate chunk " + cx + "," + cz + " in " + area);
                count++;
            }
            check(count > before, "Empty region");
        }
        check(remaining.isEmpty() && count == area.count(), "Incomplete region enumeration " + area);
    }

    private static void largest()
    {
        int r = 65536;
        var square = new PredictionArea("square", -1, 0, r, r);
        check(square.count() == 8193L * 8193 && square.regions().size() == 257 * 257, "Largest square");
        var circle = new PredictionArea("circle", -1, 0, r, r);
        var ellipse = new PredictionArea("ellipse", -1, 0, r, r);
        check(circle.count() == ellipse.count(), "High-radius circle and ellipse disagree");
        check(ellipse.contains(-4097, 0) && !ellipse.contains(-4097, -1), "Exact ellipse edge");
        check(!ellipse.contains(4095, 4095), "Ellipse overflow at far corner");
        check(!circle.contains(4095, 4095), "Circle overflow at far corner");
        var thin = new PredictionArea("rectangle", -1, -1, r, 1);
        check(thin.count() == 8193L * 2, "Thin rectangle across z=0");
        var longEllipse = new PredictionArea("ellipse", -1, -1, r, 1);
        check(longEllipse.count() == 8193L + 1, "Thin ellipse across z=0");
        var diamond = new PredictionArea("diamond", -1, 0, r, r);
        check(diamond.contains(-2049, 2048) && !diamond.contains(-2049, 2049), "Diamond edge");
    }

    public static void main(String[] args)
    {
        var random = new Random(0x5eed);
        for (String shape : SHAPES)
        {
            boolean asymmetric = shape.equals("ellipse") || shape.equals("rectangle");
            for (int center : new int[]{-1024, -513, -512, -17, -16, -1, 0, 1, 15, 16, 511, 512, 1024})
            {
                verify(new PredictionArea(shape, center, -center, 1, 1));
                verify(new PredictionArea(shape, center, center - 1, 32, asymmetric ? 55 : 32));
            }
            for (int i = 0; i < 64; i++)
            {
                int rx = random.nextInt(1, 100), rz = asymmetric ? random.nextInt(1, 100) : rx;
                verify(new PredictionArea(shape, random.nextInt(-2000, 2001), random.nextInt(-2000, 2001), rx, rz));
            }
            verify(new PredictionArea(shape, -29_999_935, 29_999_935, 64, 64));
            if (!asymmetric) reject(shape, 0, 0, 2, 1);
            for (int radius : new int[]{Integer.MIN_VALUE, -1, 0, 65537, Integer.MAX_VALUE})
                reject(shape, 0, 0, radius, radius);
        }
        reject("", 0, 0, 1, 1);
        reject("triangular", 0, 0, 1, 1);
        reject("rectangle", 0, 0, 0, 1);
        reject("ellipse", 0, 0, 1, 65537);
        for (int center : new int[]{-29_999_999, 29_999_999, Integer.MIN_VALUE, Integer.MAX_VALUE})
        {
            reject("circle", center, 0, 1, 1);
            reject("square", 0, center, 1, 1);
        }
        largest();
        System.out.println("PredictionArea OK: 455 block-oracle cases, five shapes, region order, bounds and maximum radii");
    }
}
