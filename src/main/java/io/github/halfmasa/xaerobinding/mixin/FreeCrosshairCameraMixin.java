package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.1
import io.github.halfmasa.xaerobinding.feature.freecrosshair.FreeCrosshair;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class FreeCrosshairCameraMixin
{
    @Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
    private void halfmasa$allowThirdPersonCameraThroughWalls(float distance, CallbackInfoReturnable<Float> callback)
    {
        if (FreeCrosshair.isActive()) callback.setReturnValue(distance);
    }
}
//#endif
