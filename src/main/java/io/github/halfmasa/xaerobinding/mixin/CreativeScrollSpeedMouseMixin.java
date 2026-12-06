package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.1
import io.github.halfmasa.xaerobinding.feature.CreativeScrollSpeed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
//#if MC > 1.21.1
import net.minecraft.client.ScrollWheelHandler;
//#else
//$$ import com.llamalad7.mixinextras.sugar.Local;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#endif
import net.minecraft.world.entity.player.Abilities;
import org.joml.Vector2i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

@Mixin(MouseHandler.class)
public abstract class CreativeScrollSpeedMouseMixin
{
    //#if MC > 1.21.1
    @WrapOperation(method = "onScroll(JDD)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/ScrollWheelHandler;onMouseScroll(DD)Lorg/joml/Vector2i;"))
    private Vector2i halfmasa$creativeFlightScroll(ScrollWheelHandler handler, double x, double y, Operation<Vector2i> original)
    {
        Vector2i steps = original.call(handler, x, y);
        if (CreativeScrollSpeed.INSTANCE.onScroll(Minecraft.getInstance(), steps.y))
            return new Vector2i();
        return steps;
    }
    //#else
    //$$ @Inject(method = "onScroll(JDD)V", at = @At(value = "INVOKE",
    //$$         target = "Lnet/minecraft/client/player/LocalPlayer;isSpectator()Z"), cancellable = true)
    //$$ private void halfmasa$legacyCreativeFlightScroll(long window, double x, double y, CallbackInfo ci,
    //$$                                                   @Local(ordinal = 1) int verticalSteps)
    //$$ {
    //$$     if (CreativeScrollSpeed.INSTANCE.onScroll(Minecraft.getInstance(), verticalSteps)) ci.cancel();
    //$$ }
    //#endif

    @WrapOperation(method = "onScroll(JDD)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Abilities;setFlyingSpeed(F)V"))
    private void halfmasa$replaceSpectatorSpeed(Abilities abilities, float speed, Operation<Void> original)
    {
        if (!CreativeScrollSpeed.INSTANCE.replacesSpectatorScroll(Minecraft.getInstance())) original.call(abilities, speed);
    }
}
//#endif
