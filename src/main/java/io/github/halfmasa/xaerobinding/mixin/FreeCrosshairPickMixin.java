package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.1
import io.github.halfmasa.xaerobinding.feature.freecrosshair.FreeCrosshair;
import io.github.halfmasa.xaerobinding.feature.freecrosshair.FreeCrosshairPicking;
import net.minecraft.client.Minecraft;
//#if MC >= 1.21.11
import net.minecraft.client.player.LocalPlayer;
//#else
//$$ import net.minecraft.client.renderer.GameRenderer;
//#endif
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//#if MC >= 1.21.11
@Mixin(LocalPlayer.class)
//#else
//$$ @Mixin(GameRenderer.class)
//#endif
public abstract class FreeCrosshairPickMixin {
    @Inject(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;",
            at = @At("HEAD"), cancellable = true)
    //#if MC >= 1.21.11
    private static void halfmasa$pickAtCursor(Entity cameraEntity, double blockReach, double entityReach,
    //#else
    //$$ private void halfmasa$pickAtCursor(Entity cameraEntity, double blockReach, double entityReach,
    //#endif
                                            float partialTicks, CallbackInfoReturnable<HitResult> cir) {
        if (!FreeCrosshair.isActive() || cameraEntity != Minecraft.getInstance().player
                || Minecraft.getInstance().player.isSpectator()) return;
        HitResult hit = FreeCrosshairPicking.pick(cameraEntity, blockReach, entityReach, partialTicks);
        if (hit != null) cir.setReturnValue(hit);
    }
}
//#endif
