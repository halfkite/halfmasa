package io.github.halfmasa.xaerobinding.feature.voxy.predict;

//#if MC == 26.3
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.RandomSupport;

import java.util.ArrayList;

import static io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionSampler.*;
import static net.minecraft.world.level.biome.Biomes.*;
import static net.minecraft.world.level.block.Blocks.*;

/** Stateless placement on a jittered 4-block grid, reconstructed from the existing surface cache. */
final class PredictionTrees
{
    static final int MAX_HEIGHT = 18;
    static final int MAX_SLOPE = 3;
    private static final int GRID = 4;
    private static final Tree[] NONE = new Tree[0];

    enum Kind
    {
        OAK(OAK_LOG, OAK_LEAVES, 6, 2),
        BIRCH(BIRCH_LOG, BIRCH_LEAVES, 7, 2),
        SPRUCE(SPRUCE_LOG, SPRUCE_LEAVES, 9, 2),
        PINE(SPRUCE_LOG, SPRUCE_LEAVES, 15, 3),
        DARK(DARK_OAK_LOG, DARK_OAK_LEAVES, 8, 3),
        PALE(PALE_OAK_LOG, PALE_OAK_LEAVES, 8, 3),
        JUNGLE_TREE(JUNGLE_LOG, JUNGLE_LEAVES, 13, 3),
        CHERRY(CHERRY_LOG, CHERRY_LEAVES, 7, 3),
        ACACIA(ACACIA_LOG, ACACIA_LEAVES, 6, 3),
        MANGROVE(MANGROVE_LOG, MANGROVE_LEAVES, 8, 3);

        final Block log, leaves;
        final int height, radius;

        Kind(Block log, Block leaves, int height, int radius)
        {
            this.log = log;
            this.leaves = leaves;
            this.height = height;
            this.radius = radius;
        }
    }

    record Tree(int x, int z, int ground, int height, Kind kind, ResourceKey<Biome> biome)
    {
        int crownDepth()
        {
            if (kind == Kind.SPRUCE || kind == Kind.PINE) return height * 2 / 3;
            return kind == Kind.ACACIA ? 2 : 4;
        }

        int radius(int fromTop)
        {
            if (kind == Kind.SPRUCE || kind == Kind.PINE)
                return Math.min(kind.radius, (fromTop + 1) / 2);
            if (kind == Kind.ACACIA) return fromTop == 0 ? 2 : 3;
            return fromTop == 0 || fromTop == crownDepth() - 1 ? kind.radius - 1 : kind.radius;
        }
    }

    private PredictionTrees() {}

    // Chance per cell at 100% density. Keep tree type and position stable when density changes.
    private static int chance(ResourceKey<Biome> b)
    {
        if (b == DARK_FOREST || b == PALE_GARDEN || b == JUNGLE || b == BAMBOO_JUNGLE) return 56;
        if (b == FOREST || b == BIRCH_FOREST || b == DAPPLED_FOREST || b == OLD_GROWTH_BIRCH_FOREST
                || b == TAIGA || b == SNOWY_TAIGA || b == MANGROVE_SWAMP) return 42;
        if (b == OLD_GROWTH_PINE_TAIGA || b == OLD_GROWTH_SPRUCE_TAIGA || b == CHERRY_GROVE
                || b == FLOWER_FOREST || b == GROVE) return 30;
        if (b == SPARSE_JUNGLE || b == WINDSWEPT_FOREST || b == SWAMP) return 16;
        if (b == SAVANNA || b == SAVANNA_PLATEAU || b == WINDSWEPT_SAVANNA || b == WOODED_BADLANDS) return 7;
        if (b == PLAINS || b == SUNFLOWER_PLAINS || b == MEADOW || b == SNOWY_PLAINS) return 2;
        return 0;
    }

    private static Kind species(ResourceKey<Biome> b, long random)
    {
        if (b == DARK_FOREST) return Kind.DARK;
        if (b == PALE_GARDEN) return Kind.PALE;
        if (b == MANGROVE_SWAMP) return Kind.MANGROVE;
        if (b == CHERRY_GROVE) return Kind.CHERRY;
        if (b == JUNGLE || b == SPARSE_JUNGLE || b == BAMBOO_JUNGLE) return Kind.JUNGLE_TREE;
        if (b == BIRCH_FOREST || b == OLD_GROWTH_BIRCH_FOREST) return Kind.BIRCH;
        if (b == SAVANNA || b == SAVANNA_PLATEAU || b == WINDSWEPT_SAVANNA) return Kind.ACACIA;
        if (b == OLD_GROWTH_PINE_TAIGA || b == OLD_GROWTH_SPRUCE_TAIGA) return (random & 1) == 0 ? Kind.PINE : Kind.SPRUCE;
        if (b == TAIGA || b == SNOWY_TAIGA || b == GROVE || b == SNOWY_PLAINS) return Kind.SPRUCE;
        if ((b == FOREST || b == FLOWER_FOREST || b == DAPPLED_FOREST) && (random & 3) == 0) return Kind.BIRCH;
        return Kind.OAK;
    }

    static Tree[] generate(long salt, int cx, int cz, long[] columns, int step, int density)
    {
        if (density <= 0 || step >= 8 || columns == null) return NONE;
        ArrayList<Tree> trees = null;
        int width = 16 / step;
        for (int z = 0; z < 16; z += GRID)
        for (int x = 0; x < 16; x += GRID)
        {
            int bx = cx * 16 + x, bz = cz * 16 + z;
            long bits = RandomSupport.mixStafford13(salt ^ PredictionArea.pack(bx, bz));
            int px = x + 1 + (int) (bits & 1), pz = z + 1 + (int) ((bits >>> 1) & 1);
            int sx = px / step, sz = pz / step;
            long column = columns[sz * width + sx];
            if (column == 0 || fluidTop(column) != top(column)) continue;
            var b = biome(column);
            if ((bits >>> 16) % 10000 >= chance(b) * density) continue;
            int ground = top(column);
            if (ground + MAX_HEIGHT > 319) continue;
            if (sx > 0 && steep(columns[sz * width + sx - 1], ground)
                    || sx + 1 < width && steep(columns[sz * width + sx + 1], ground)
                    || sz > 0 && steep(columns[(sz - 1) * width + sx], ground)
                    || sz + 1 < width && steep(columns[(sz + 1) * width + sx], ground)) continue;
            Kind kind = species(b, bits >>> 2);
            int height = kind.height + (int) ((bits >>> 5) & 3);
            if (trees == null) trees = new ArrayList<>();
            trees.add(new Tree(cx * 16 + px, cz * 16 + pz, ground, height, kind, b));
        }
        return trees == null ? NONE : trees.toArray(Tree[]::new);
    }

    private static boolean steep(long neighbor, int ground)
    {
        return neighbor == 0 || Math.abs(top(neighbor) - ground) > MAX_SLOPE;
    }
}
//#endif
