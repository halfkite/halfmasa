package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.1
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.halfmasa.xaerobinding.feature.freecrosshair.FreeCrosshair;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
//#if MC >= 26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
//#if MC >= 26.2
import net.minecraft.client.gui.Hud;
//#else
//$$ import net.minecraft.client.gui.Gui;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//#if MC >= 26.2
@Mixin(Hud.class)
//#else
//$$ @Mixin(Gui.class)
//#endif
public abstract class FreeCrosshairHudMixin {
    @Unique private boolean halfmasa$translatedCrosshair;

    //#if MC >= 26.1.2
    @WrapOperation(method = "extractCrosshair", at =
    //#else
    //$$ @WrapOperation(method = "renderCrosshair", at =
    //#endif
            @At(value = "INVOKE",
            target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"))
    private boolean halfmasa$allowCrosshairInThirdPerson(CameraType type, Operation<Boolean> original) {
        return original.call(type) || FreeCrosshair.isActive();
    }

    // Move vanilla crosshair and its attack indicator; preserve the resource pack sprite.
    //#if MC >= 26.1.2
    @Inject(method = "extractCrosshair", at = @At("HEAD"))
    //#if MC >= 26.4
    //$$ private void halfmasa$translateCrosshair(GuiGraphicsExtractor graphics, CallbackInfo ci) {
    //#else
    private void halfmasa$translateCrosshair(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
    //#endif
    //#else
    //$$ @Inject(method = "renderCrosshair", at = @At("HEAD"))
    //$$ private void halfmasa$translateCrosshair(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
    //#endif
        halfmasa$translatedCrosshair = FreeCrosshair.isActive();
        if (!halfmasa$translatedCrosshair) return;
        //#if MC >= 1.21.8
        graphics.pose().pushMatrix();
        //#else
        //$$ graphics.pose().pushPose();
        //#endif
        float offsetX = (float)(FreeCrosshair.x() * graphics.guiWidth() - graphics.guiWidth() / 2);
        float offsetY = (float)(FreeCrosshair.y() * graphics.guiHeight() - graphics.guiHeight() / 2);
        //#if MC >= 1.21.8
        graphics.pose().translate(offsetX, offsetY);
        //#else
        //$$ graphics.pose().translate(offsetX, offsetY, 0.0F);
        //#endif
    }

    //#if MC >= 26.1.2
    @Inject(method = "extractCrosshair", at = @At("RETURN"))
    //#if MC >= 26.4
    //$$ private void halfmasa$restoreCrosshair(GuiGraphicsExtractor graphics, CallbackInfo ci) {
    //#else
    private void halfmasa$restoreCrosshair(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
    //#endif
    //#else
    //$$ @Inject(method = "renderCrosshair", at = @At("RETURN"))
    //$$ private void halfmasa$restoreCrosshair(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
    //#endif
        if (halfmasa$translatedCrosshair) {
            //#if MC >= 1.21.8
            graphics.pose().popMatrix();
            //#else
            //$$ graphics.pose().popPose();
            //#endif
            halfmasa$translatedCrosshair = false;
        }
    }
}
//#endif
