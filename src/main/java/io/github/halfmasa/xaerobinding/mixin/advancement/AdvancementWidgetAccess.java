//#if MC >= 1.21.11
package io.github.halfmasa.xaerobinding.mixin.advancement;

import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AdvancementWidget.class)
public interface AdvancementWidgetAccess {
    @Accessor("advancementNode")
    AdvancementNode halfmasa$node();

    @Accessor("display")
    DisplayInfo halfmasa$display();

    @Accessor("progress")
    AdvancementProgress halfmasa$progress();
}
//#endif
