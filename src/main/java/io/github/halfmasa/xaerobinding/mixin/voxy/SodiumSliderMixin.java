package io.github.halfmasa.xaerobinding.mixin.voxy;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.feature.voxy.ui.VoxyNumberScreen;
import net.caffeinemc.mods.sodium.client.config.structure.IntegerOption;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.gui.options.control.SliderControl$SliderControlElement", remap = false)
public abstract class SodiumSliderMixin
{
    @Shadow @Final private IntegerOption option;
    @Shadow public abstract int getSliderX();
    @Shadow public abstract int getSliderY();

    // The row already checked left click, visibility and bounds. Leave the track to the original control.
    @Inject(method = "mouseClicked", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/gui/options/control/SliderControl$SliderControlElement;isMouseOverSlider(DD)Z"),
            cancellable = true)
    private void halfmasa$editNumber(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir)
    {
        if (VoxyNumberScreen.overValue(this.option, this.getSliderX(), this.getSliderY(), event.x(), event.y()))
        {
            VoxyNumberScreen.open(this.option);
            cir.setReturnValue(true);
        }
    }
}
//#endif
