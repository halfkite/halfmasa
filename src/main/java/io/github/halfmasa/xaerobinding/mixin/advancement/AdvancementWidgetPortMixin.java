//#if MC >= 1.21.11
package io.github.halfmasa.xaerobinding.mixin.advancement;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.halfmasa.xaerobinding.feature.advancement.AdvancementOptions;
import io.github.halfmasa.xaerobinding.feature.advancement.AdvancementViewport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(AdvancementWidget.class)
public abstract class AdvancementWidgetPortMixin {
    @Shadow @Final private Minecraft minecraft;

    //#if MC >= 26.1.2
    @ModifyExpressionValue(method = {"extractRenderState", "isMouseOver"}, at = @At(value = "INVOKE",
    //#else
    //$$ @ModifyExpressionValue(method = {"draw", "isMouseOver"}, at = @At(value = "INVOKE",
    //#endif
            //#if MC >= 26.3
            target = "Lnet/minecraft/advancements/DisplayInfo;hidden()Z"), require = 2)
            //#else
            //$$ target = "Lnet/minecraft/advancements/DisplayInfo;isHidden()Z"), require = 2)
            //#endif
    private boolean halfmasa$hideKnownAdvancement(boolean hidden) {
        return hidden && !(io.github.halfmasa.xaerobinding.compat.MinecraftClientCompat.getScreen(minecraft) instanceof AdvancementsScreen screen
                && AdvancementOptions.showKnownHidden(screen));
    }

    //#if MC >= 26.1.2
    @ModifyConstant(method = "extractHover", constant = @Constant(intValue = 113), require = 1)
    //#else
    //$$ @ModifyConstant(method = "drawHover", constant = @Constant(intValue = 113), require = 1)
    //#endif
    private int halfmasa$tooltipBottom(int original) {
        return io.github.halfmasa.xaerobinding.compat.MinecraftClientCompat.getScreen(minecraft) instanceof AdvancementsScreen screen
                ? AdvancementViewport.of(screen).contentHeight() : original;
    }
}
//#endif
