//#if MC >= 1.21.1
package io.github.halfmasa.xaerobinding.mixin.guiopacity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.feature.guiopacity.ContainerOpacity;
//#if MC >= 26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//#if MC < 1.21.8
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#endif

@Mixin(Screen.class)
public abstract class ContainerBackdropOpacityMixin {
    //#if MC >= 26.1.2
    @WrapOperation(method = "extractTransparentBackground", at = @At(value = "INVOKE", target =
    //#else
    //$$ @WrapOperation(method = "renderTransparentBackground", at = @At(value = "INVOKE", target =
    //#endif
            //#if MC >= 26.1.2
            "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fillGradient(IIIIII)V"), require = 1)
            //#else
            //$$ "Lnet/minecraft/client/gui/GuiGraphics;fillGradient(IIIIII)V"), require = 1)
            //#endif
    //#if MC >= 26.1.2
    private void halfmasa$drawBackdrop(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom,
    //#else
    //$$ private void halfmasa$drawBackdrop(GuiGraphics graphics, int left, int top, int right, int bottom,
    //#endif
                                       int start, int end, Operation<Void> original) {
        int opacity = Configs.GUI_OPACITY_BACKGROUND.getIntegerValue();
        if (opacity == ContainerOpacity.VANILLA_BACKDROP || !ContainerOpacity.appliesTo((Screen) (Object) this)) {
            original.call(graphics, left, top, right, bottom, start, end);
        } else if (opacity > 0) {
            int alpha = ContainerOpacity.alpha(opacity) << 24;
            original.call(graphics, left, top, right, bottom, (start & 0xFFFFFF) | alpha, (end & 0xFFFFFF) | alpha);
        }
    }

    //#if MC >= 1.21.8
    //#if MC >= 26.1.2
    @WrapOperation(method = "extractBlurredBackground", at = @At(value = "INVOKE", target =
    //#else
    //$$ @WrapOperation(method = "renderBlurredBackground", at = @At(value = "INVOKE", target =
    //#endif
            //#if MC >= 26.1.2
            "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blurBeforeThisStratum()V"), require = 1)
            //#else
            //$$ "Lnet/minecraft/client/gui/GuiGraphics;blurBeforeThisStratum()V"), require = 1)
            //#endif
    //#if MC >= 26.1.2
    private void halfmasa$blurBackdrop(GuiGraphicsExtractor graphics, Operation<Void> original) {
    //#else
    //$$ private void halfmasa$blurBackdrop(GuiGraphics graphics, Operation<Void> original) {
    //#endif
        if (!Configs.GUI_OPACITY_NO_BLUR.getBooleanValue() || !ContainerOpacity.appliesTo((Screen) (Object) this)) {
            original.call(graphics);
        }
    }
    //#else
    //$$ @Inject(method = "renderBlurredBackground", at = @At("HEAD"), cancellable = true, require = 1)
    //$$ private void halfmasa$skipBlur(CallbackInfo ci) {
    //$$     if (Configs.GUI_OPACITY_NO_BLUR.getBooleanValue() && ContainerOpacity.appliesTo((Screen) (Object) this)) {
    //$$         ci.cancel();
    //$$     }
    //$$ }
    //#endif
}
//#endif
