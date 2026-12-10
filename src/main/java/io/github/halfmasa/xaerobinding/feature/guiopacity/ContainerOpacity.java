//#if MC >= 1.21.11
package io.github.halfmasa.xaerobinding.feature.guiopacity;

import io.github.halfmasa.xaerobinding.config.Configs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

public final class ContainerOpacity {
    public static final int VANILLA_BACKDROP = 75;

    private ContainerOpacity() {
    }

    public static boolean appliesTo(Screen screen) {
        return Configs.GUI_OPACITY.getBooleanValue()
                && screen instanceof AbstractContainerScreen<?>
                && screen.getClass().getPackageName().equals(AbstractContainerScreen.class.getPackageName())
                && Minecraft.getInstance().level != null;
    }

    public static int alpha(int percent) {
        return (255 * Math.clamp(percent, 0, 100) + 50) / 100;
    }
}
//#endif
