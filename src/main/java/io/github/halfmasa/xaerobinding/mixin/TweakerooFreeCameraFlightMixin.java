package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.1
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.halfmasa.xaerobinding.feature.CreativeScrollSpeed;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "fi.dy.masa.tweakeroo.util.CameraEntity", remap = false)
public abstract class TweakerooFreeCameraFlightMixin
{
    @WrapOperation(method = "handleMotion", at = @At(value = "INVOKE",
            target = "Lfi/dy/masa/tweakeroo/util/CameraEntity;getMoveSpeed()D"), require = 0)
    private double halfmasa$scaleCameraSpeed(Operation<Double> original)
    {
        return CreativeScrollSpeed.INSTANCE.effectiveCameraSpeed(original.call());
    }
}
//#endif
