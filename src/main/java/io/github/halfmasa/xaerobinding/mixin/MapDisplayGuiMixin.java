package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.1
import com.llamalad7.mixinextras.sugar.Local;
import io.github.halfmasa.xaerobinding.feature.treasuremap.TreasureMapFeature;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
//#if MC >= 26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Gui.class, priority = 900)
public abstract class MapDisplayGuiMixin
{
    //#if MC >= 26.1.2
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    //#else
    //$$ @Inject(method = "render", at = @At("HEAD"))
    //#endif
    private void halfmasa$resetMapHudBounds(CallbackInfo ci)
    {
        TreasureMapFeature.beginHudFrame();
    }

    // MaLiLib dispatches MiniHUD's overlay at TAIL with the default injection order.
    //#if MC >= 26.1.2
    @Inject(method = "extractRenderState", at = @At("TAIL"), order = 1100)
    //#else
    //$$ @Inject(method = "render", at = @At("TAIL"), order = 1100)
    //#endif
    //#if MC >= 26.2
    private void halfmasa$drawMapHud(DeltaTracker delta, boolean renderLevel, boolean renderGui, CallbackInfo ci,
                                    @Local(ordinal = 0) GuiGraphicsExtractor graphics)
    {
        if (renderLevel && !Minecraft.getInstance().gui.hud.isHidden())
            TreasureMapFeature.renderHud(graphics);
    }
    //#elseif MC >= 26.1.2
    //$$ private void halfmasa$drawMapHud(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci)
    //$$ {
    //$$     if (!Minecraft.getInstance().options.hideGui) TreasureMapFeature.renderHud(graphics);
    //$$ }
    //#else
    //$$ private void halfmasa$drawMapHud(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci)
    //$$ {
    //$$     if (!Minecraft.getInstance().options.hideGui) TreasureMapFeature.renderHud(graphics);
    //$$ }
    //#endif
}
//#endif
