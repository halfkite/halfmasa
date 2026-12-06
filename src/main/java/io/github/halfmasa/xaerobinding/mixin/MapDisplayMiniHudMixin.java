package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.1
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fi.dy.masa.malilib.config.HudAlignment;
//#if MC >= 1.21.11
import fi.dy.masa.malilib.render.GuiContext;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
import io.github.halfmasa.xaerobinding.feature.treasuremap.TreasureMapFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Pseudo
@Mixin(targets = "fi.dy.masa.minihud.event.RenderHandler", remap = false)
public abstract class MapDisplayMiniHudMixin
{
    //#if MC >= 26.1.2
    @WrapOperation(method = "onExtractGuiOverlayPost", at = @At(value = "INVOKE",
            target = "Lfi/dy/masa/malilib/render/RenderUtils;renderText(Lfi/dy/masa/malilib/render/GuiContext;IIDIILfi/dy/masa/malilib/config/HudAlignment;ZZZLjava/util/List;)I"),
            require = 0)
    private int halfmasa$measureMiniHud(GuiContext context, int x, int y, double scale, int color, int background,
                                      HudAlignment alignment, boolean drawBackground, boolean shadow,
                                      boolean potionOffset, List<String> lines, Operation<Integer> original)
    //#elseif MC >= 1.21.11
    //$$ @WrapOperation(method = "onRenderGameOverlayPostAdvanced", at = @At(value = "INVOKE",
    //$$         target = "Lfi/dy/masa/malilib/render/RenderUtils;renderText(Lfi/dy/masa/malilib/render/GuiContext;IIDIILfi/dy/masa/malilib/config/HudAlignment;ZZZLjava/util/List;)I"),
    //$$         require = 0)
    //$$ private int halfmasa$measureMiniHud(GuiContext context, int x, int y, double scale, int color, int background,
    //$$                                   HudAlignment alignment, boolean drawBackground, boolean shadow,
    //$$                                   boolean potionOffset, List<String> lines, Operation<Integer> original)
    //#elseif MC >= 1.21.8
    //$$ @WrapOperation(method = {"onRenderGameOverlayPost", "onRenderGameOverlayPostAdvanced"}, at = @At(value = "INVOKE",
    //$$         target = "Lfi/dy/masa/malilib/render/RenderUtils;renderText(Lnet/minecraft/class_332;IIDIILfi/dy/masa/malilib/config/HudAlignment;ZZZLjava/util/List;)I"),
    //$$         require = 0)
    //$$ private int halfmasa$measureMiniHud(GuiGraphics context, int x, int y, double scale, int color, int background,
    //$$                                   HudAlignment alignment, boolean drawBackground, boolean shadow,
    //$$                                   boolean potionOffset, List<String> lines, Operation<Integer> original)
    //#else
    //$$ @WrapOperation(method = "onRenderGameOverlayPost", at = @At(value = "INVOKE",
    //$$         target = "Lfi/dy/masa/malilib/render/RenderUtils;renderText(IIDIILfi/dy/masa/malilib/config/HudAlignment;ZZZLjava/util/List;Lnet/minecraft/class_332;)I"),
    //$$         require = 0)
    //$$ private int halfmasa$measureMiniHud(int x, int y, double scale, int color, int background,
    //$$                                   HudAlignment alignment, boolean drawBackground, boolean shadow,
    //$$                                   boolean potionOffset, List<String> lines, GuiGraphics context, Operation<Integer> original)
    //#endif
    {
        TreasureMapFeature.setMeasuringMiniHud(true);
        try
        {
            //#if MC >= 1.21.8
            return original.call(context, x, y, scale, color, background, alignment, drawBackground, shadow, potionOffset, lines);
            //#else
            //$$ return original.call(x, y, scale, color, background, alignment, drawBackground, shadow, potionOffset, lines, context);
            //#endif
        }
        finally
        {
            TreasureMapFeature.setMeasuringMiniHud(false);
        }
    }
}
//#endif
