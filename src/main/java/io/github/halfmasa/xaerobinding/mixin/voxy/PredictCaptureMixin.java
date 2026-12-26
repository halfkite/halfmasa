package io.github.halfmasa.xaerobinding.mixin.voxy;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionOverlay;
import me.cortex.voxy.common.voxelization.VoxelizedSection;
import me.cortex.voxy.common.world.WorldEngine;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "me.cortex.voxy.common.world.WorldUpdater", remap = false)
public abstract class PredictCaptureMixin
{
    @Inject(method = "insertUpdate", at = @At("RETURN"))
    private static void halfmasa$real(WorldEngine engine, VoxelizedSection section, CallbackInfo ci)
    {
        PredictionOverlay.captured(engine, section.x, section.z);
    }
}
//#endif
