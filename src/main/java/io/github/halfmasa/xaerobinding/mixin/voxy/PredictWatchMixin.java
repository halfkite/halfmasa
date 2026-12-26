package io.github.halfmasa.xaerobinding.mixin.voxy;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.rendering.SectionUpdateRouter", remap = false)
public abstract class PredictWatchMixin
{
    @Inject(method = "watch(JI)Z", at = @At("RETURN"))
    private void halfmasa$watch(long key, int flags, CallbackInfoReturnable<Boolean> result)
    {
        if (result.getReturnValueZ()) PredictionOverlay.watch(this, key, true);
    }

    @Inject(method = "unwatch(JI)Z", at = @At("RETURN"))
    private void halfmasa$unwatch(long key, int flags, CallbackInfoReturnable<Boolean> result)
    {
        if (result.getReturnValueZ()) PredictionOverlay.watch(this, key, false);
    }
}
//#endif
