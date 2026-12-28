package io.github.halfmasa.xaerobinding.feature.minihud;

//#if MC >= 1.21.11
import fi.dy.masa.malilib.render.InventoryOverlayContext;
//#else
//$$ import fi.dy.masa.malilib.render.InventoryOverlay.Context;
//#endif
import io.github.halfmasa.xaerobinding.config.Configs;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** The hover test and the draw pass query the same two inventories on the render thread. */
public final class LitematicaPreviewFrame
{
    private static LitematicaPreviewFrame current;
//#if MC >= 1.21.11
    private record Target(Level level, BlockPos pos, long revision, InventoryOverlayContext context) {}
//#else
//$$     private record Target(Level level, BlockPos pos, long revision, Context context) {}
//#endif
    private Target first;
    private Target second;

    private LitematicaPreviewFrame() {}

    public static void render(Runnable draw)
    {
        if (!Configs.MINIHUD_CONTAINER_PREVIEW_OPTIMIZATION.getBooleanValue())
        {
            draw.run();
            return;
        }
        LitematicaPreviewFrame previous = current;
        current = new LitematicaPreviewFrame();
        PreviewCache.enterWorld();
        try { draw.run(); }
        finally
        {
            PreviewCache.exitWorld();
            current = previous;
        }
    }

//#if MC >= 1.21.11
    public static InventoryOverlayContext lookup(Level level, BlockPos pos, Supplier<InventoryOverlayContext> query)
//#else
//$$     public static Context lookup(Level level, BlockPos pos, Supplier<Context> query)
//#endif
    {
        LitematicaPreviewFrame frame = current;
        if (frame == null || level == null || pos == null || !PreviewCache.worldActive()) return query.get();
        long revision = PreviewCache.revision();
        if (matches(frame.first, level, pos, revision)) return frame.first.context;
        if (matches(frame.second, level, pos, revision)) return frame.second.context;
        var result = query.get();
        frame.second = frame.first;
        frame.first = new Target(level, pos.immutable(), revision, result);
        return result;
    }

    private static boolean matches(Target target, Level level, BlockPos pos, long revision)
    {
        return target != null && target.level == level && target.revision == revision && target.pos.equals(pos);
    }
}
