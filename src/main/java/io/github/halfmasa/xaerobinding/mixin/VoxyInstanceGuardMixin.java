package io.github.halfmasa.xaerobinding.mixin;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyCacheActions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "me.cortex.voxy.commonImpl.VoxyCommon", remap = false)
public abstract class VoxyInstanceGuardMixin
{
    @Inject(method = "createInstance", at = @At("HEAD"), cancellable = true)
    private static void halfmasa$avoidLockedCache(CallbackInfo ci)
    {
        if (VoxyCacheActions.blockReopen()) ci.cancel();
    }
}
//#endif
