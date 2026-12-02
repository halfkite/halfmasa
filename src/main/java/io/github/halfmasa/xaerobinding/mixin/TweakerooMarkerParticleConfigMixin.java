package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.1
import fi.dy.masa.malilib.config.options.ConfigBoolean;
import io.github.halfmasa.xaerobinding.compat.TweakerooMarkerParticles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ConfigBoolean.class, remap = false)
public abstract class TweakerooMarkerParticleConfigMixin
{
    @Inject(method = "getBooleanValue", at = @At("HEAD"), cancellable = true)
    private void halfmasa$allowSelectedMarker(CallbackInfoReturnable<Boolean> cir)
    {
        if (TweakerooMarkerParticles.bypasses((ConfigBoolean) (Object) this))
            cir.setReturnValue(false);
    }
}
//#endif
