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
@Mixin(targets = "me.cortex.voxy.client.core.rendering.building.RenderDataFactory", remap = false)
public abstract class PredictMeshMixin
{
    @Shadow @Final private WorldEngine world;

    @Redirect(method = {"generateMesh", "acquireNeighborData"}, at = @At(value = "INVOKE",
            target = "Lme/cortex/voxy/common/world/WorldSection;_unsafeGetRawDataArray()[J"))
    private long[] halfmasa$geometry(WorldSection section)
    {
        return PredictionOverlay.render(world, section);
    }

    @Redirect(method = "generateMesh", at = @At(value = "INVOKE",
            target = "Lme/cortex/voxy/common/world/WorldSection;getNonEmptyChildren()B"))
    private byte halfmasa$childMask(WorldSection section)
    {
        return PredictionOverlay.children(world, section);
    }
}
//#endif
