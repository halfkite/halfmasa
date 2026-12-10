//#if MC >= 1.21.11
package io.github.halfmasa.xaerobinding.feature.advancement;

import io.github.halfmasa.xaerobinding.config.Configs;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;

public final class AdvancementOptions {
    private static final boolean CUSTOM_DETAILS = FabricLoader.getInstance().isModLoaded("betteradvancementinfo");

    private AdvancementOptions() {
    }

    private static boolean usesVanillaScreen(AdvancementsScreen screen) {
        return screen != null && screen.getClass() == AdvancementsScreen.class
                && Configs.BETTER_ADVANCEMENTS.getBooleanValue();
    }

    public static boolean showKnownHidden(AdvancementsScreen screen) {
        return usesVanillaScreen(screen) && Configs.ADVANCEMENTS_SHOW_UNCOMPLETED.getBooleanValue();
    }

    public static boolean details(AdvancementsScreen screen) {
        return usesVanillaScreen(screen) && !CUSTOM_DETAILS && Configs.ADVANCEMENTS_DETAILS.getBooleanValue();
    }

    public static boolean bigger(AdvancementsScreen screen) {
        return usesVanillaScreen(screen) && Configs.ADVANCEMENTS_BIGGER.getBooleanValue();
    }
}
//#endif
