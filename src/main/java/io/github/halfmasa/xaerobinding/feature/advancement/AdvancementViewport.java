//#if MC >= 1.21.11
package io.github.halfmasa.xaerobinding.feature.advancement;

import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;

public interface AdvancementViewport {
    Geometry halfmasa$advancementGeometry();

    static Geometry of(AdvancementsScreen screen) {
        return ((AdvancementViewport) (Object) screen).halfmasa$advancementGeometry();
    }

    record Geometry(int width, int height) {
        public static final Geometry VANILLA =
                new Geometry(AdvancementsScreen.WINDOW_WIDTH, AdvancementsScreen.WINDOW_HEIGHT);

        public int contentWidth() {
            return width - 18;
        }

        public int contentHeight() {
            return height - 27;
        }
    }
}
//#endif
