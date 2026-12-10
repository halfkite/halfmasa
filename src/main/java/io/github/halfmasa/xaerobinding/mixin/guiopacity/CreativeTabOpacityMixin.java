//#if MC >= 1.21.11
package io.github.halfmasa.xaerobinding.mixin.guiopacity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//#if MC >= 26.4
//$$ import net.minecraft.client.gui.GuiPipeline;
//$$ import net.minecraft.client.Minecraft;
//$$ import net.minecraft.client.gui.components.ItemTabButton;
//#elseif MC >= 26.3
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//#else
//$$ import com.mojang.blaze3d.pipeline.RenderPipeline;
//#endif
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.feature.guiopacity.ContainerOpacity;
//#if MC >= 26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//#if MC >= 26.4
//$$ @Mixin(ItemTabButton.class)
//#else
@Mixin(CreativeModeInventoryScreen.class)
//#endif
public abstract class CreativeTabOpacityMixin {
    //#if MC >= 26.4
    //$$ @WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE", target =
    //$$         "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V"),
    //$$         require = 1)
    //#else
    //#if MC >= 26.1.2
    @WrapOperation(method = "extractTabButton", at = @At(value = "INVOKE", target =
    //#else
    //$$ @WrapOperation(method = "renderTabButton", at = @At(value = "INVOKE", target =
    //#endif
            //#if MC >= 26.3
            "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"),
            //#elseif MC >= 26.1.2
            //$$ "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"),
            //#else
            //$$ "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"),
            //#endif
            require = 1)
    //#endif
    private void halfmasa$drawTabBackground(
                                           //#if MC >= 26.4
                                           //$$ GuiGraphicsExtractor graphics, GuiPipeline pipeline,
                                           //#else
                                           //#if MC >= 26.1.2
                                           GuiGraphicsExtractor graphics, RenderPipeline pipeline,
                                           //#else
                                           //$$ GuiGraphics graphics, RenderPipeline pipeline,
                                           //#endif
                                           //#endif
                                           Identifier sprite, int x, int y, int width, int height,
                                           Operation<Void> original) {
        int opacity = Configs.GUI_OPACITY_PANEL.getIntegerValue();
        //#if MC >= 26.4
        //$$ var currentScreen = Minecraft.getInstance().gui.screen();
        //$$ if (opacity == 100 || !(currentScreen instanceof CreativeModeInventoryScreen)
        //$$         || !ContainerOpacity.appliesTo(currentScreen)) {
        //#else
        if (opacity == 100 || !ContainerOpacity.appliesTo((CreativeModeInventoryScreen) (Object) this)) {
        //#endif
            original.call(graphics, pipeline, sprite, x, y, width, height);
        } else if (opacity > 0) {
            int color = (ContainerOpacity.alpha(opacity) << 24) | 0xFFFFFF;
            graphics.blitSprite(pipeline, sprite, x, y, width, height, color);
        }
    }
}
//#endif
