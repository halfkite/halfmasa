//#if MC >= 26.4
//$$ package io.github.halfmasa.xaerobinding.mixin;
//$$
//$$ import io.github.halfmasa.xaerobinding.config.Configs;
//$$ import net.minecraft.client.Minecraft;
//$$ import net.minecraft.client.gui.components.spectator.SpectatorGui;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.ModifyArg;
//$$
//$$ @Mixin(SpectatorGui.class)
//$$ public abstract class SpectatorActionHudMixin {
//$$     @ModifyArg(method = "extractAction", at = @At(value = "INVOKE", target =
//$$             "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textWithBackdrop(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIII)V"),
//$$             index = 3, require = 1)
//$$     private int halfmasa$raiseSpectatorLabel(int y) {
//$$         var player = Minecraft.getInstance().player;
//$$         return player != null && player.isSpectator() && Configs.ALL_MODE_HUD.getBooleanValue()
//$$                 && Configs.SPECTATOR_STATUS_BAR.getBooleanValue() ? y - 24 : y;
//$$     }
//$$ }
//#endif
