//#if MC >= 1.21.1
package io.github.halfmasa.xaerobinding.mixin.advancement;

import io.github.halfmasa.xaerobinding.feature.advancement.AdvancementViewport;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementTabType;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(AdvancementTab.class)
public abstract class AdvancementTabLayoutMixin {
    @Shadow public abstract AdvancementsScreen getScreen();
    @Shadow public abstract AdvancementTabType getType();

    @Unique
    private AdvancementViewport.Geometry halfmasa$treeGeometry() {
        return AdvancementViewport.of(getScreen());
    }

    //#if MC >= 26.2
    @ModifyConstant(method = {"extractContents", "extractTooltips", "tick", "scroll", "canScrollHorizontally"},
    //#elseif MC >= 26.1.2
    //$$ @ModifyConstant(method = {"extractContents", "extractTooltips", "scroll", "canScrollHorizontally"},
    //#elseif MC >= 1.21.11
    //$$ @ModifyConstant(method = {"drawContents", "drawTooltips", "scroll", "canScrollHorizontally"},
    //#else
    //$$ @ModifyConstant(method = {"drawContents", "drawTooltips", "scroll"},
    //#endif
            //#if MC >= 1.21.11
            constant = @Constant(intValue = 234), require = 5)
            //#else
            //$$ constant = @Constant(intValue = 234), require = 4)
            //#endif
    private int halfmasa$width(int original) {
        return halfmasa$treeGeometry().contentWidth();
    }

    //#if MC >= 26.2
    @ModifyConstant(method = {"extractContents", "extractTooltips", "tick", "scroll", "canScrollVertically"},
    //#elseif MC >= 26.1.2
    //$$ @ModifyConstant(method = {"extractContents", "extractTooltips", "scroll", "canScrollVertically"},
    //#elseif MC >= 1.21.11
    //$$ @ModifyConstant(method = {"drawContents", "drawTooltips", "scroll", "canScrollVertically"},
    //#else
    //$$ @ModifyConstant(method = {"drawContents", "drawTooltips", "scroll"},
    //#endif
            //#if MC >= 1.21.11
            constant = @Constant(intValue = 113), require = 5)
            //#else
            //$$ constant = @Constant(intValue = 113), require = 4)
            //#endif
    private int halfmasa$height(int original) {
        return halfmasa$treeGeometry().contentHeight();
    }

    //#if MC >= 26.4
    //$$ @ModifyConstant(method = "centerIfNeeded", constant = @Constant(intValue = 117), require = 1)
    //#else
    //#if MC >= 26.1.2
    @ModifyConstant(method = "extractContents", constant = @Constant(intValue = 117), require = 1)
    //#else
    //$$ @ModifyConstant(method = "drawContents", constant = @Constant(intValue = 117), require = 1)
    //#endif
    //#endif
    private int halfmasa$centerX(int original) {
        return halfmasa$treeGeometry().contentWidth() / 2;
    }

    //#if MC >= 26.4
    //$$ @ModifyConstant(method = "centerIfNeeded", constant = @Constant(intValue = 56), require = 1)
    //#else
    //#if MC >= 26.1.2
    @ModifyConstant(method = "extractContents", constant = @Constant(intValue = 56), require = 1)
    //#else
    //$$ @ModifyConstant(method = "drawContents", constant = @Constant(intValue = 56), require = 1)
    //#endif
    //#endif
    private int halfmasa$centerY(int original) {
        return halfmasa$treeGeometry().contentHeight() / 2;
    }

    // The outer loop includes a tile before the origin and another past the visible edge.
    //#if MC >= 26.1.2
    @ModifyConstant(method = "extractContents", constant = @Constant(intValue = 15), require = 1)
    //#else
    //$$ @ModifyConstant(method = "drawContents", constant = @Constant(intValue = 15), require = 1)
    //#endif
    private int halfmasa$tileLimitX(int original) {
        return halfmasa$treeGeometry().contentWidth() / 16 + 1;
    }

    //#if MC >= 26.1.2
    @ModifyConstant(method = "extractContents", constant = @Constant(intValue = 8), require = 1)
    //#else
    //$$ @ModifyConstant(method = "drawContents", constant = @Constant(intValue = 8), require = 1)
    //#endif
    private int halfmasa$tileLimitY(int original) {
        return halfmasa$treeGeometry().contentHeight() / 16 + 1;
    }

    //#if MC >= 26.1.2
    @ModifyVariable(method = {"extractTab", "extractIcon", "isMouseOver"}, at = @At("HEAD"),
    //#else
    //$$ @ModifyVariable(method = {"drawTab", "drawIcon", "isMouseOver"}, at = @At("HEAD"),
    //#endif
            argsOnly = true, ordinal = 0, require = 3)
    private int halfmasa$rightTabAnchor(int original) {
        return getType() == AdvancementTabType.RIGHT
                ? original + halfmasa$treeGeometry().width() - AdvancementViewport.Geometry.VANILLA.width() : original;
    }

    //#if MC >= 26.1.2
    @ModifyVariable(method = {"extractTab", "extractIcon", "isMouseOver"}, at = @At("HEAD"),
    //#else
    //$$ @ModifyVariable(method = {"drawTab", "drawIcon", "isMouseOver"}, at = @At("HEAD"),
    //#endif
            argsOnly = true, ordinal = 1, require = 3)
    private int halfmasa$bottomTabAnchor(int original) {
        return getType() == AdvancementTabType.BELOW
                ? original + halfmasa$treeGeometry().height() - AdvancementViewport.Geometry.VANILLA.height() : original;
    }
}
//#endif
