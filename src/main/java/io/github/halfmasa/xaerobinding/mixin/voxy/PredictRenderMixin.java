package io.github.halfmasa.xaerobinding.mixin.voxy;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionOverlay;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.WorldSection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.rendering.building.RenderGenerationService", remap = false)
public abstract class PredictRenderMixin
{
    @Shadow @Final private WorldEngine world;

    @Redirect(method = "acquireSection", at = @At(value = "INVOKE",
            target = "Lme/cortex/voxy/common/world/WorldEngine;acquireIfExists(J)Lme/cortex/voxy/common/world/WorldSection;"))
    private WorldSection halfmasa$acquire(WorldEngine engine, long key)
    {
        return PredictionOverlay.requested(engine, key) ? engine.acquire(key) : engine.acquireIfExists(key);
    }

    @Redirect(method = "computeAndRequestRequiredModels(Lit/unimi/dsi/fastutil/ints/IntOpenHashSet;Lme/cortex/voxy/common/world/WorldSection;)V",
            at = @At(value = "INVOKE", target = "Lme/cortex/voxy/common/world/WorldSection;_unsafeGetRawDataArray()[J"))
    private long[] halfmasa$models(WorldSection section)
    {
        return PredictionOverlay.render(world, section);
    }
}
//#endif
