//#if MC >= 1.21.1
package io.github.halfmasa.xaerobinding.mixin.advancement;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//#if MC >= 26.4
//$$ import net.minecraft.client.gui.GuiPipeline;
//#elseif MC >= 26.3
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//#elseif MC >= 1.21.8
//$$ import com.mojang.blaze3d.pipeline.RenderPipeline;
//#elseif MC >= 1.21.3
//$$ import java.util.function.Function;
//$$ import net.minecraft.client.renderer.RenderType;
//#endif
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.feature.advancement.AdvancementOptions;
import io.github.halfmasa.xaerobinding.feature.advancement.AdvancementViewport;
//#if MC >= 26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.network.chat.Component;
//#if MC >= 1.21.11
import net.minecraft.resources.Identifier;
//#else
//$$ import net.minecraft.resources.ResourceLocation;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AdvancementsScreen.class)
public abstract class AdvancementScreenLayoutMixin extends Screen implements AdvancementViewport {
    @Unique private Geometry halfmasa$geometry = Geometry.VANILLA;

    protected AdvancementScreenLayoutMixin(Component title) {
        super(title);
    }

    @Override
    public Geometry halfmasa$advancementGeometry() {
        return halfmasa$geometry;
    }

    @Inject(method = "repositionElements", at = @At("HEAD"), require = 1)
    private void halfmasa$updateGeometry(CallbackInfo ci) {
        if (!AdvancementOptions.bigger((AdvancementsScreen) (Object) this)) {
            halfmasa$geometry = Geometry.VANILLA;
            return;
        }
        int margin = Configs.ADVANCEMENTS_MARGIN.getIntegerValue();
        // Keep the vanilla header tabs and the footer button outside the tree.
        halfmasa$geometry = new Geometry(Math.max(Geometry.VANILLA.width(), width - 2 * Math.max(30, margin)),
                Math.max(Geometry.VANILLA.height(), height - 2 * Math.max(36, margin)));
    }

    //#if MC >= 26.2
    @ModifyConstant(method = {"repositionElements", "mouseClicked"}, constant = @Constant(intValue = 252), require = 2)
    //#elseif MC >= 26.1.2
    //$$ @ModifyConstant(method = {"extractRenderState", "mouseClicked"}, constant = @Constant(intValue = 252), require = 2)
    //#else
    //$$ @ModifyConstant(method = {"render", "mouseClicked"}, constant = @Constant(intValue = 252), require = 2)
    //#endif
    private int halfmasa$windowWidth(int original) {
        return halfmasa$geometry.width();
    }

    //#if MC >= 26.2
    @ModifyConstant(method = {"repositionElements", "mouseClicked"}, constant = @Constant(intValue = 140), require = 2)
    //#elseif MC >= 26.1.2
    //$$ @ModifyConstant(method = {"extractRenderState", "mouseClicked"}, constant = @Constant(intValue = 140), require = 2)
    //#else
    //$$ @ModifyConstant(method = {"render", "mouseClicked"}, constant = @Constant(intValue = 140), require = 2)
    //#endif
    private int halfmasa$windowHeight(int original) {
        return halfmasa$geometry.height();
    }

    //#if MC >= 26.1.2
    @ModifyConstant(method = "extractInside", constant = @Constant(intValue = 234), require = 1)
    //#else
    //$$ @ModifyConstant(method = "renderInside", constant = @Constant(intValue = 234), require = 1)
    //#endif
    private int halfmasa$insideWidth(int original) {
        return halfmasa$geometry.contentWidth();
    }

    //#if MC >= 26.1.2
    @ModifyConstant(method = "extractInside", constant = @Constant(intValue = 113), require = 2)
    //#else
    //$$ @ModifyConstant(method = "renderInside", constant = @Constant(intValue = 113), require = 2)
    //#endif
    private int halfmasa$insideHeight(int original) {
        return halfmasa$geometry.contentHeight();
    }

    //#if MC >= 26.1.2
    @ModifyConstant(method = "extractInside", constant = @Constant(intValue = 117), require = 1)
    //#else
    //$$ @ModifyConstant(method = "renderInside", constant = @Constant(intValue = 117), require = 1)
    //#endif
    private int halfmasa$centerX(int original) {
        return halfmasa$geometry.contentWidth() / 2;
    }

    //#if MC >= 26.1.2
    @ModifyConstant(method = "extractInside", constant = @Constant(intValue = 56), require = 1)
    //#else
    //$$ @ModifyConstant(method = "renderInside", constant = @Constant(intValue = 56), require = 1)
    //#endif
    private int halfmasa$centerY(int original) {
        return halfmasa$geometry.contentHeight() / 2;
    }

    //#if MC >= 26.1.2
    @WrapOperation(method = "extractWindow", at = @At(value = "INVOKE", target =
    //#else
    //$$ @WrapOperation(method = "renderWindow", at = @At(value = "INVOKE", target =
    //#endif
            //#if MC >= 26.4
            //$$ "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"),
            //#elseif MC >= 26.3
            "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"),
            //#elseif MC >= 26.1.2
            //$$ "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"),
            //#elseif MC >= 1.21.11
            //$$ "Lnet/minecraft/client/gui/GuiGraphics;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"),
            //#elseif MC >= 1.21.8
            //$$ "Lnet/minecraft/client/gui/GuiGraphics;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"),
            //#elseif MC >= 1.21.3
            //$$ "Lnet/minecraft/client/gui/GuiGraphics;blit(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"),
            //#else
            //$$ "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V"),
            //#endif
            require = 1)
    private void halfmasa$drawFrame(
                                    //#if MC >= 26.4
                                    //$$ GuiGraphicsExtractor graphics, GuiPipeline pipeline,
                                    //#elseif MC >= 26.1.2
                                    GuiGraphicsExtractor graphics, RenderPipeline pipeline,
                                    //#elseif MC >= 1.21.8
                                    //$$ GuiGraphics graphics, RenderPipeline pipeline,
                                    //#elseif MC >= 1.21.3
                                    //$$ GuiGraphics graphics, Function<ResourceLocation, RenderType> pipeline,
                                    //#else
                                    //$$ GuiGraphics graphics,
                                    //#endif
                                    //#if MC >= 1.21.11
                                    Identifier texture,
                                    //#else
                                    //$$ ResourceLocation texture,
                                    //#endif
                                    //#if MC >= 1.21.3
                                    int x, int y, float u, float v, int sourceWidth, int sourceHeight,
                                    int textureWidth, int textureHeight, Operation<Void> original) {
                                    //#else
                                    //$$ int x, int y, int u, int v, int sourceWidth, int sourceHeight, Operation<Void> original) {
                                    //#endif
        if (halfmasa$geometry.equals(Geometry.VANILLA)) {
            //#if MC >= 1.21.3
            original.call(graphics, pipeline, texture, x, y, u, v, sourceWidth, sourceHeight, textureWidth, textureHeight);
            //#else
            //$$ original.call(graphics, texture, x, y, u, v, sourceWidth, sourceHeight);
            //#endif
            return;
        }

        int[] sourceX = {0, 9, sourceWidth - 9, sourceWidth};
        int[] sourceY = {0, 18, sourceHeight - 9, sourceHeight};
        int[] destX = {0, 9, halfmasa$geometry.width() - 9, halfmasa$geometry.width()};
        int[] destY = {0, 18, halfmasa$geometry.height() - 9, halfmasa$geometry.height()};
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                if (row == 1 && column == 1) {
                    continue;
                }
                //#if MC >= 1.21.3
                graphics.blit(pipeline, texture, x + destX[column], y + destY[row],
                        u + sourceX[column], v + sourceY[row], destX[column + 1] - destX[column],
                        destY[row + 1] - destY[row], sourceX[column + 1] - sourceX[column],
                        sourceY[row + 1] - sourceY[row], textureWidth, textureHeight);
                //#else
                //$$ graphics.blit(texture, x + destX[column], y + destY[row],
                //$$         u + sourceX[column], v + sourceY[row], destX[column + 1] - destX[column],
                //$$         destY[row + 1] - destY[row], sourceX[column + 1] - sourceX[column],
                //$$         sourceY[row + 1] - sourceY[row], 256, 256);
                //#endif
            }
        }
    }
}
//#endif
