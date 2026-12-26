package io.github.halfmasa.xaerobinding.mixin;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyCacheActions;
import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionService;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.ClientSessionEvents", remap = false)
public abstract class VoxySessionMixin
{
    @Inject(method = "sessionStart", at = @At("HEAD"))
    private static void halfmasa$beginSession(CallbackInfo ci)
    {
        VoxyCacheActions.sessionStarted();
        PredictionService.disconnect();
    }

    @Inject(method = "sessionEnd", at = @At("RETURN"))
    private static void halfmasa$finishSession(CallbackInfo ci)
    {
        VoxyCacheActions.sessionEnded();
        PredictionService.disconnect();
    }
}
//#endif
