//#if MC >= 1.21.1 && MC < 1.21.3
//$$ package io.github.halfmasa.xaerobinding.mixin.guiopacity;
//$$
//$$ import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//$$ import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//$$ import io.github.halfmasa.xaerobinding.config.Configs;
//$$ import io.github.halfmasa.xaerobinding.feature.guiopacity.ContainerOpacity;
//$$ import net.minecraft.client.gui.GuiGraphics;
//$$ import net.minecraft.client.gui.screens.inventory.MerchantScreen;
//$$ import net.minecraft.resources.ResourceLocation;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$
//$$ @Mixin(MerchantScreen.class)
//$$ public abstract class MerchantPanelOpacityMixin {
//$$     @WrapOperation(method = "renderBg", at = @At(value = "INVOKE", target =
//$$             "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIFFIIII)V"), require = 1)
//$$     private void halfmasa$drawTradingPanel(GuiGraphics graphics, ResourceLocation texture,
//$$             int x, int y, int z, float u, float v, int width, int height,
//$$             int textureWidth, int textureHeight, Operation<Void> original) {
//$$         int opacity = Configs.GUI_OPACITY_PANEL.getIntegerValue();
//$$         if (opacity == 100 || !ContainerOpacity.appliesTo((MerchantScreen) (Object) this)) {
//$$             original.call(graphics, texture, x, y, z, u, v, width, height, textureWidth, textureHeight);
//$$         } else if (opacity > 0) {
//$$             ContainerOpacity.drawWithAlpha(graphics, opacity,
//$$                     () -> original.call(graphics, texture, x, y, z, u, v, width, height, textureWidth, textureHeight));
//$$         }
//$$     }
//$$ }
//#endif
