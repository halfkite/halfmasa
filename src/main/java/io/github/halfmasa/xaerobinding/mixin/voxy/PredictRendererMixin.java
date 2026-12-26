package io.github.halfmasa.xaerobinding.mixin.voxy;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionOverlay;
import me.cortex.voxy.client.core.rendering.hierachical.AsyncNodeManager;
import me.cortex.voxy.common.world.WorldEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.VoxyRenderSystem", remap = false)
public abstract class PredictRendererMixin
{
    @Shadow @Final private WorldEngine worldIn;
    @Shadow @Final private AsyncNodeManager nodeManager;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void halfmasa$bind(CallbackInfo ci)
    {
        PredictionOverlay.bind(worldIn, (PredictionOverlay.Nodes) nodeManager);
    }

    @Inject(method = "shutdown", at = @At("HEAD"))
    private void halfmasa$unbind(CallbackInfo ci)
    {
        PredictionOverlay.unbind((PredictionOverlay.Nodes) nodeManager);
    }
}
//#endif
