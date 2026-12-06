package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.1
import io.github.halfmasa.xaerobinding.compat.MinecraftClientCompat;
import io.github.halfmasa.xaerobinding.feature.freecrosshair.FreeCrosshair;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class FreeCrosshairScreenMixin {
    //#if MC >= 26.2
    @Inject(method = "setScreenAndShow", at = @At("HEAD"))
    //#else
    //$$ @Inject(method = "setScreen", at = @At("HEAD"))
    //#endif
    private void halfmasa$leaveFreeCrosshair(Screen screen, CallbackInfo ci) {
        if (screen != null && MinecraftClientCompat.getScreen((Minecraft)(Object)this) == null) {
            FreeCrosshair.onScreenOpening();
        }
    }
}
//#endif
