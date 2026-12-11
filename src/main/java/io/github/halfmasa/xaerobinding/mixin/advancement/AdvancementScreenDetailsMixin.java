//#if MC >= 1.21.1
package io.github.halfmasa.xaerobinding.mixin.advancement;

import io.github.halfmasa.xaerobinding.feature.advancement.AdvancementDetailPanel;
import io.github.halfmasa.xaerobinding.feature.advancement.AdvancementOptions;
import io.github.halfmasa.xaerobinding.feature.advancement.AdvancementViewport;
//#if MC >= 26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
//#if MC >= 1.21.10
import net.minecraft.client.input.MouseButtonEvent;
//#endif
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AdvancementsScreen.class)
public abstract class AdvancementScreenDetailsMixin extends Screen {
    @Shadow private AdvancementTab selectedTab;
    //#if MC >= 26.2
    @Shadow private int leftPos;
    //#endif
    @Unique private final AdvancementDetailPanel halfmasa$panel = new AdvancementDetailPanel();
    @Unique private AdvancementWidget halfmasa$pinned;
    @Unique private AdvancementWidget halfmasa$shown;

    protected AdvancementScreenDetailsMixin(Component title) {
        super(title);
    }

    @Unique
    private AdvancementWidget halfmasa$hoveredWidget(double mouseX, double mouseY) {
        if (selectedTab == null) {
            return null;
        }
        AdvancementTabAccess tab = (AdvancementTabAccess) selectedTab;
        //#if MC >= 26.2
        return tab.halfmasa$hovered();
        //#else
        //$$ var geometry = AdvancementViewport.of((AdvancementsScreen) (Object) this);
        //$$ int x = (int) mouseX - (width - geometry.width()) / 2 - 9;
        //$$ int y = (int) mouseY - (height - geometry.height()) / 2 - 18;
        //$$ if (x < 0 || x >= geometry.contentWidth() || y < 0 || y >= geometry.contentHeight()) {
        //$$     return null;
        //$$ }
        //$$ int scrollX = net.minecraft.util.Mth.floor(tab.halfmasa$scrollX());
        //$$ int scrollY = net.minecraft.util.Mth.floor(tab.halfmasa$scrollY());
        //$$ for (AdvancementWidget widget : tab.halfmasa$widgets().values()) {
        //$$     if (widget.isMouseOver(scrollX, scrollY, x, y)) {
        //$$         return widget;
        //$$     }
        //$$ }
        //$$ return null;
        //#endif
    }

    //#if MC >= 26.1.2
    @Inject(method = "extractRenderState", at = @At("TAIL"), require = 1)
    //#else
    //$$ @Inject(method = "render", at = @At("TAIL"), require = 1)
    //#endif
    //#if MC >= 26.4
    //$$ private void halfmasa$drawDetails(GuiGraphicsExtractor graphics, CallbackInfo ci) {
    //$$     int mouseX = graphics.mouseX();
    //$$     int mouseY = graphics.mouseY();
    //#else
    //#if MC >= 26.1.2
    private void halfmasa$drawDetails(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
    //#else
    //$$ private void halfmasa$drawDetails(GuiGraphics graphics, int mouseX, int mouseY,
    //#endif
                                      float tickDelta, CallbackInfo ci) {
    //#endif
        AdvancementsScreen screen = (AdvancementsScreen) (Object) this;
        if (!AdvancementOptions.details(screen)) {
            halfmasa$clearDetails();
            return;
        }

        if (halfmasa$pinned != null) {
            halfmasa$shown = halfmasa$pinned;
        } else if (!halfmasa$panel.contains(mouseX, mouseY)) {
            halfmasa$shown = halfmasa$hoveredWidget(mouseX, mouseY);
        }
        if (halfmasa$shown == null) {
            halfmasa$panel.hide();
            return;
        }
        int frameWidth = AdvancementViewport.of(screen).width();
        //#if MC >= 26.2
        int frameLeft = leftPos;
        //#else
        //$$ int frameLeft = (width - frameWidth) / 2;
        //#endif
        halfmasa$panel.draw(graphics, halfmasa$shown, frameLeft + frameWidth, width, height);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, require = 1)
    //#if MC >= 1.21.10
    private void halfmasa$handlePanelClick(MouseButtonEvent event, boolean doubleClick,
                                           CallbackInfoReturnable<Boolean> cir) {
        double x = event.x();
        double y = event.y();
        int button = event.button();
    //#else
    //$$ private void halfmasa$handlePanelClick(double x, double y, int button,
    //$$                                        CallbackInfoReturnable<Boolean> cir) {
    //#endif
        if (!AdvancementOptions.details((AdvancementsScreen) (Object) this)) {
            return;
        }

        if (halfmasa$panel.contains(x, y)) {
            if (button == 1) {
                String target = halfmasa$panel.copyTarget(x, y);
                if (target != null) {
                    minecraft.keyboardHandler.setClipboard(target);
                }
            } else if (button == 0) {
                halfmasa$pinned = halfmasa$pinned == halfmasa$shown ? null : halfmasa$shown;
            }
            cir.setReturnValue(true);
        } else if (button == 0) {
            AdvancementWidget hovered = halfmasa$hoveredWidget(x, y);
            halfmasa$pinned = halfmasa$pinned == hovered ? null : hovered;
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true, require = 1)
    private void halfmasa$handlePanelScroll(double x, double y, double horizontal, double vertical,
                                            CallbackInfoReturnable<Boolean> cir) {
        if (AdvancementOptions.details((AdvancementsScreen) (Object) this)
                && halfmasa$panel.scroll(x, y, vertical)) {
            cir.setReturnValue(true);
        }
    }

    //#if MC >= 26.3
    @Inject(method = {"onAdvancementsUpdated", "onAdvancementsCleared", "removed"}, at = @At("HEAD"), require = 3)
    //#else
    //$$ @Inject(method = {"onAdvancementsCleared", "removed"}, at = @At("HEAD"), require = 2)
    //#endif
    private void halfmasa$resetDetails(CallbackInfo ci) {
        halfmasa$clearDetails();
    }

    //#if MC < 26.3
    //$$ @Inject(method = "onUpdateAdvancementProgress", at = @At("TAIL"), require = 1)
    //$$ private void halfmasa$updateDetails(net.minecraft.advancements.AdvancementNode node,
    //$$         net.minecraft.advancements.AdvancementProgress progress, CallbackInfo ci) {
    //$$     halfmasa$panel.clear();
    //$$ }
    //#endif

    @Inject(method = "onSelectedTabChanged", at = @At("HEAD"), require = 1)
    private void halfmasa$resetTabDetails(net.minecraft.advancements.AdvancementHolder tab, CallbackInfo ci) {
        halfmasa$clearDetails();
    }

    @Unique
    private void halfmasa$clearDetails() {
        halfmasa$pinned = null;
        halfmasa$shown = null;
        halfmasa$panel.clear();
    }
}
//#endif
