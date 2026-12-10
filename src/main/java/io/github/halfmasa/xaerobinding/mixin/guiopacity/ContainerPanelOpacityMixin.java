//#if MC >= 1.21.11
package io.github.halfmasa.xaerobinding.mixin.guiopacity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//#if MC >= 26.4
//$$ import net.minecraft.client.gui.GuiPipeline;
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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.AbstractMountInventoryScreen;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.CartographyTableScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CrafterScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.inventory.GrindstoneScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({
        AbstractFurnaceScreen.class, AbstractMountInventoryScreen.class, BeaconScreen.class,
        BrewingStandScreen.class, CartographyTableScreen.class, ContainerScreen.class, CrafterScreen.class,
        CraftingScreen.class, CreativeModeInventoryScreen.class, DispenserScreen.class, EnchantmentScreen.class,
        GrindstoneScreen.class, HopperScreen.class, InventoryScreen.class, ItemCombinerScreen.class,
        LoomScreen.class, MerchantScreen.class, ShulkerBoxScreen.class, StonecutterScreen.class
})
public abstract class ContainerPanelOpacityMixin {
    // These vanilla extractBackground calls submit the panel texture. Slot contents and work
    // indicators use separate calls or sprites, and recipe books have their own renderer.
    //#if MC >= 26.1.2
    @WrapOperation(method = "extractBackground", at = @At(value = "INVOKE", target =
    //#else
    //$$ @WrapOperation(method = "renderBg", at = @At(value = "INVOKE", target =
    //#endif
            //#if MC >= 26.4
            //$$ "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"),
            //#elseif MC >= 26.3
            "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"),
            //#elseif MC >= 26.1.2
            //$$ "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"),
            //#else
            //$$ "Lnet/minecraft/client/gui/GuiGraphics;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"),
            //#endif
            require = 1)
    private void halfmasa$drawPanel(
                                    //#if MC >= 26.4
                                    //$$ GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier texture,
                                    //#else
                                    //#if MC >= 26.1.2
                                    GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier texture,
                                    //#else
                                    //$$ GuiGraphics graphics, RenderPipeline pipeline, Identifier texture,
                                    //#endif
                                    //#endif
                                    int x, int y, float u, float v, int width, int height,
                                    int textureWidth, int textureHeight, Operation<Void> original) {
        int opacity = Configs.GUI_OPACITY_PANEL.getIntegerValue();
        if (opacity == 100 || !ContainerOpacity.appliesTo((Screen) (Object) this)) {
            original.call(graphics, pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
        } else if (opacity > 0) {
            int color = (ContainerOpacity.alpha(opacity) << 24) | 0xFFFFFF;
            graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight, color);
        }
    }
}
//#endif
