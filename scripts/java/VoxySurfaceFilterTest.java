import io.github.halfmasa.xaerobinding.feature.voxy.VoxySurfaceFilter;

import java.util.Arrays;
import java.util.Random;
import java.util.function.LongToIntFunction;
import java.util.stream.IntStream;

import static io.github.halfmasa.xaerobinding.feature.voxy.VoxySurfaceFilter.*;

/** Standalone JDK test. Compile with VoxySurfaceFilter.java, then run VoxySurfaceFilterTest. */
public final class VoxySurfaceFilterTest
{
    private static final long STONE = 1L << 27;
    private static final long GRANITE = 2L << 27;
    private static final long SOIL = 3L << 27;
    private static final long WATER = 4L << 27;
    private static final long BRICKS = 5L << 27;
    private static final long GLASS = 6L << 27;
    private static final long BIOME = 1L << 47;
    private static final long SKY = 1L << 56;
    private static final long LAMP = 1L << 60;
    private static final Options BARE = new Options(0, false, false);
    private static final Options DEFAULTS = new Options(16, true, true);
    private static final LongToIntFunction TYPE = value -> switch ((int) ((value >>> 27) & 0xfffff))
    {
        case 0 -> AIR;
        case 1, 2 -> ROCK;
        case 3 -> TERRAIN;
        case 4 -> FLUID;
        case 5 -> STRUCTURE;
        case 6 -> TRANSPARENT;
        default -> throw new AssertionError("Invalid test voxel");
    };

    private static void check(boolean ok, String what)
    {
        if (!ok) throw new AssertionError(what);
    }

    private static long[][] solid(int sections)
    {
        long[][] data = new long[sections][4096];
        for (long[] slice : data) Arrays.fill(slice, STONE);
        return data;
    }

    private static long[][] copy(long[][] source)
    {
        return Arrays.stream(source).map(long[]::clone).toArray(long[][]::new);
    }

    private static void put(long[][] data, int x, int y, int z, long value)
    {
        data[y >>> 4][((y & 15) << 8) | (z << 4) | x] = value;
    }

    private static long at(long[][] data, int x, int y, int z)
    {
        return data[y >>> 4][((y & 15) << 8) | (z << 4) | x];
    }

    private static long[][] run(VoxySurfaceFilter filter, long[][] source, Options options)
    {
        long[][] data = copy(source);
        int changed = filter.filter(data, TYPE, options);
        int counted = 0, air = 0;
        for (int section = 0; section < data.length; section++)
        for (int i = 0; i < 4096; i++)
        {
            long before = source[section][i], after = data[section][i];
            if (before == after) continue;
            counted++;
            int x = i & 15, y = (section << 4) + (i >>> 8), z = (i >>> 4) & 15;
            int type = TYPE.applyAsInt(before);
            if (type == AIR) air++;
            boolean opening = type == AIR || type == FLUID;
            check(opening || (x > 0 && x < 15 && z > 0 && z < 15 && y > 0 && y < data.length * 16 - 1),
                    "Changed a wall facing an unknown neighbour");
            check(type <= FLUID && after == STONE, "Changed protected material or wrong fill");
            if (opening) check(((before >>> 56) & 15) == 0, "Filled sky-lit air or water");
        }
        check(changed == counted, "Wrong change count");
        check(filter.filledAir() == air, "Filled air count includes non-air changes");
        check(filter.filter(data, TYPE, options) == 0, "Second pass changed terrain");
        check(filter.filledAir() == 0, "Stale air count");
        return data;
    }

    private static void darkPitAndSea()
    {
        // No SkyLight data. A narrow pit and a roof of glass should still reveal the floor.
        long[][] world = solid(24);
        long floor = SOIL | BIOME | LAMP;
        for (int y = 3; y < 384; y++)
        {
            put(world, 5, y, 6, y == 253 ? GLASS : 0);
            put(world, 6, y, 6, GRANITE | BIOME | LAMP);
            put(world, 9, y, 10, y < 90 ? WATER | BIOME | (Math.min(15L, y / 5L) << 56) : 0);
            put(world, 9, y, 11, GRANITE | BIOME);
        }
        put(world, 5, 2, 6, floor);
        put(world, 9, 2, 10, floor);
        put(world, 10, 46, 10, GLASS);
        put(world, 8, 45, 10, BRICKS);
        put(world, 5, 1, 6, GRANITE);
        long[][] data = run(new VoxySurfaceFilter(), world, BARE);
        put(world, 5, 1, 6, STONE);
        check(Arrays.deepEquals(world, data), "Exposed pit, ocean, wall, seabed or glass changed");
    }

    private static void caveDepth()
    {
        long[][] world = solid(6);
        // A side entrance under a roof bends down across several section boundaries.
        for (int y = 80; y < 96; y++) put(world, 3, y, 3, 0);
        for (int y = 4; y <= 80; y++)
        {
            put(world, 4, y, 3, 0);
            put(world, 5, y, 3, GRANITE);
        }
        put(world, 3, 79, 3, SOIL);
        var filter = new VoxySurfaceFilter();
        for (int depth : new int[]{0, 1, 16, 64})
        {
            long[][] data = run(filter, world, new Options(depth, false, false));
            check(at(data, 3, 79, 3) == SOIL, "Lost cave mouth");
            for (int y = 4; y <= 80; y++)
            {
                boolean visible = 81 - y <= depth;
                check(at(data, 4, y, 3) == (visible ? 0 : STONE), "Incorrect depth " + depth + " y=" + y);
                check(at(data, 5, y, 3) == (visible ? GRANITE : STONE), "Lost cave wall at y=" + y);
            }
        }
    }

    private static void boundariesAndRooms()
    {
        var filter = new VoxySurfaceFilter();
        long[][] west = solid(2), east = solid(2);
        for (int x = 6; x < 16; x++) put(west, x, 15, 8, 0);
        for (int x = 0; x < 9; x++) put(east, x, 15, 8, 0);
        put(west, 6, 16, 8, GRANITE);
        put(east, 8, 16, 8, SOIL);
        for (int y = 0; y < 11; y++) put(east, 8, y, 9, 0);
        for (Options options : new Options[]{BARE, DEFAULTS, new Options(16, true, false)})
        {
            long[][] left = run(filter, west, options), right = run(filter, east, options);
            for (int x = 6; x < 16; x++) check(at(left, x, 15, 8) == STONE, "Retained dark east-facing tunnel");
            for (int x = 0; x < 9; x++) check(at(right, x, 15, 8) == STONE, "Retained dark west-facing tunnel");
            check(at(right, 8, 0, 9) == 0, "Closed bottom opening");
        }

        long[][] world = solid(3);
        for (int x = 3; x < 12; x++)
        for (int z = 3; z < 12; z++)
        for (int y = 12; y < 32; y++) put(world, x, y, z, 0);
        put(world, 5, 11, 5, GRANITE);
        put(world, 6, 32, 6, SOIL);
        put(world, 7, 37, 7, BRICKS);
        put(world, 7, 38, 7, 0);
        put(world, 7, 39, 7, GRANITE);
        put(world, 4, 5, 4, LAMP); // Block light alone does not prove sky exposure.
        put(world, 11, 5, 11, SKY);
        put(world, 10, 5, 11, SOIL);
        long[][] data = run(filter, world, DEFAULTS);
        check(at(data, 4, 5, 4) == STONE, "Retained sealed pocket");
        check(at(data, 11, 5, 11) == SKY && at(data, 10, 5, 11) == SOIL, "Lost daylight evidence");
        check(at(data, 7, 38, 7) == 0 && at(data, 7, 39, 7) == GRANITE, "Lost artificial room");
        check(at(data, 4, 15, 4) == 0 && at(data, 5, 11, 5) == GRANITE && at(data, 6, 32, 6) == SOIL,
                "Lost roofed perimeter");
        long[][] builds = run(filter, world, new Options(0, false, true));
        check(at(builds, 4, 15, 4) == STONE && at(builds, 7, 38, 7) == 0, "Perimeter setting");
        long[][] pits = run(filter, world, new Options(0, true, false));
        check(at(pits, 4, 15, 4) == 0 && at(pits, 7, 38, 7) == STONE, "Build setting");

        // A skylight in the roof must not make protection depend on which corner it occupies.
        for (int cornerX : new int[]{3, 10})
        for (int cornerZ : new int[]{3, 10})
        {
            long[][] roof = solid(3);
            for (int x = 3; x <= 10; x++)
            for (int z = 3; z <= 10; z++)
            for (int y = 12; y < 32; y++) put(roof, x, y, z, 0);
            for (int y = 32; y < 48; y++) put(roof, cornerX, y, cornerZ, 0);
            long[][] protectedRoom = run(filter, roof, new Options(0, true, false));
            check(Arrays.deepEquals(roof, protectedRoom), "Skylight changed perimeter at corner " + cornerX + "," + cornerZ);
        }

        long[][] noRock = solid(2);
        for (long[] section : noRock) Arrays.fill(section, SOIL);
        put(noRock, 7, 7, 7, 0);
        check(Arrays.deepEquals(noRock, run(filter, noRock, DEFAULTS)), "Filler invented without rock");
        check(filter.filter(new long[0][], TYPE, DEFAULTS) == 0, "Empty run");
    }

    private static void naturalCaves()
    {
        var filter = new VoxySurfaceFilter();
        long[][] cave = solid(4);
        // A winding aquifer beneath solid rock crosses both sides, has an 8x8 opening
        // and a stepped floor. Neither the water nor the width proves surface exposure.
        for (int x = 0; x < 16; x++)
        for (int z = 2; z < 14; z++)
        for (int y = 9 + (x + z) % 3; y < 24; y++)
            put(cave, x, y, z, y < 14 ? WATER | LAMP : 0);
        long[][] result = run(filter, cave, DEFAULTS);
        check(Arrays.deepEquals(result, solid(4)), "Retained natural flooded cavern");

        // A flat but low opening is not a roofed perimeter either.
        long[][] low = solid(2);
        for (int x = 3; x < 11; x++)
        for (int z = 3; z < 11; z++)
        for (int y = 5; y < 8; y++) put(low, x, y, z, 0);
        check(Arrays.deepEquals(run(filter, low, DEFAULTS), solid(2)), "Retained low natural chamber");

        long[][] room = solid(3);
        for (int x = 0; x < 8; x++)
        for (int z = 4; z < 12; z++)
        for (int y = 14; y < 20; y++) put(room, x, y, z, 0);
        for (int x = 8; x < 16; x++) put(room, x, 15, 7, 0);
        put(room, 1, 13, 6, GRANITE);
        put(room, 2, 20, 7, SOIL);
        result = run(filter, room, DEFAULTS);
        check(at(result, 0, 14, 7) == 0 && at(result, 7, 19, 7) == 0
                && at(result, 1, 13, 6) == GRANITE && at(result, 2, 20, 7) == SOIL, "Lost flat roofed room");
        check(at(result, 8, 15, 7) == STONE && at(result, 15, 15, 7) == STONE, "Perimeter leaked into tunnel");

        long[][] mine = solid(2);
        for (int x = 1; x < 16; x++) put(mine, x, 5, 7, 0);
        put(mine, 1, 4, 7, BRICKS);
        result = run(filter, mine, DEFAULTS);
        check(at(result, 1, 5, 7) == 0 && at(result, 15, 5, 7) == STONE, "Build protected entire mine");
        // A daylight seed can also be the only route from a building into a room.
        // A shorter cave-depth limit must not consume the building's four-block reach.
        put(mine, 1, 5, 7, SKY);
        result = run(filter, mine, new Options(0, true, true));
        check(at(result, 4, 5, 7) == 0 && at(result, 5, 5, 7) == STONE, "Sky blocked build protection");
    }

    private static void randomRuns(int seed)
    {
        var random = new Random(seed);
        var filter = new VoxySurfaceFilter();
        long[] palette = {STONE, STONE, STONE, GRANITE, SOIL, 0, 0, 0, WATER, BRICKS, GLASS};
        for (int test = 0; test < 8; test++)
        {
            long[][] source = solid(random.nextInt(1, 7));
            for (long[] slice : source)
            for (int i = 0; i < 4096; i++)
            {
                long state = palette[random.nextInt(palette.length)];
                if (random.nextBoolean()) state |= BIOME;
                if (random.nextInt(10) == 0) state |= SKY;
                slice[i] = state;
            }
            source[0][0] = STONE | SKY;
            var options = new Options(random.nextInt(65), random.nextBoolean(), random.nextBoolean());
            long[][] result = run(filter, source, options);
            check(Arrays.deepEquals(result, run(new VoxySurfaceFilter(), source, options)), "Reused scratch changed output");
        }
    }

    public static void main(String[] args)
    {
        darkPitAndSea();
        caveDepth();
        boundariesAndRooms();
        naturalCaves();
        IntStream.range(0, 16).parallel().forEach(VoxySurfaceFilterTest::randomRuns);
        System.out.println("VoxySurfaceFilter OK: pits, sea, depth, cross-chunk tunnels, aquifers, perimeters, builds, 128 randomized runs");
    }
}
