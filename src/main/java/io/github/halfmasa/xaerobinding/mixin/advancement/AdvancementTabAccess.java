//#if MC >= 1.21.11
package io.github.halfmasa.xaerobinding.mixin.advancement;

import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AdvancementTab.class)
public interface AdvancementTabAccess {
    //#if MC >= 26.2
    @Accessor("hovered")
    AdvancementWidget halfmasa$hovered();
    //#else
    //$$ @Accessor("widgets")
    //$$ java.util.Map<net.minecraft.advancements.AdvancementHolder, AdvancementWidget> halfmasa$widgets();
    //$$ @Accessor("scrollX") double halfmasa$scrollX();
    //$$ @Accessor("scrollY") double halfmasa$scrollY();
    //#endif
}
//#endif
