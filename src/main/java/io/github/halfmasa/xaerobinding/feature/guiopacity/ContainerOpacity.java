//#if MC >= 1.21.1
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

    //#if MC < 1.21.3
    //$$ public static void drawWithAlpha(net.minecraft.client.gui.GuiGraphics graphics, int opacity, Runnable draw) {
    //$$     float[] previous = com.mojang.blaze3d.systems.RenderSystem.getShaderColor().clone();
    //$$     graphics.setColor(previous[0], previous[1], previous[2], previous[3] * opacity / 100.0F);
    //$$     try {
    //$$         draw.run();
    //$$     } finally {
    //$$         graphics.setColor(previous[0], previous[1], previous[2], previous[3]);
    //$$     }
    //$$ }
    //#endif

    public static int alpha(int percent) {
        return (255 * Math.clamp(percent, 0, 100) + 50) / 100;
    }
}
//#endif
