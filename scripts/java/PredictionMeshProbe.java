package io.github.halfmasa.voxysmoke.mixin;

import io.github.halfmasa.voxysmoke.VoxyPredictionProbe;
import me.cortex.voxy.client.core.rendering.building.BuiltSection;
import me.cortex.voxy.common.world.WorldSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "me.cortex.voxy.client.core.rendering.building.RenderDataFactory", remap = false)
public abstract class PredictionMeshProbe {
    @Inject(method = "generateMesh", at = @At("RETURN"))
    private void recordMesh(WorldSection section, CallbackInfoReturnable<BuiltSection> result) {
        if ((section.x >> (4-section.lvl)) == 1 && (section.z >> (4-section.lvl)) == -2
                && section.getNonEmptyChildren() == 0 && !result.getReturnValue().isEmpty()) {
            VoxyPredictionProbe.mesh = true;
        }
    }
}
