//#if MC >= 1.21.1
package io.github.halfmasa.xaerobinding.feature.advancement;

import io.github.halfmasa.xaerobinding.mixin.advancement.AdvancementWidgetAccess;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
//#if MC >= 26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.network.chat.Component;

public final class AdvancementDetailPanel {
    private static final int ROW_HEIGHT = 12;
    private static final int LIST_TOP = 44;
    private static final int DONE = 0xFF88EE88;
    private static final int PENDING = 0xFFFF8888;

    private record Row(String criterion, Component label, int color) {
    }

    private AdvancementWidget widget;
    private List<Row> rows = List.of();
    private int completed;
    private int total;
    private int scroll;
    private int x;
    private int y;
    private int width;
    private int height;
    private int visibleRows;
    private boolean drawn;

    public void clear() {
        widget = null;
        rows = List.of();
        scroll = 0;
        drawn = false;
    }

    public void hide() {
        drawn = false;
    }

    private void read(AdvancementWidget nextWidget) {
        if (widget == nextWidget) {
            return;
        }

        widget = nextWidget;
        scroll = 0;
        var access = (AdvancementWidgetAccess) widget;
        var advancement = access.halfmasa$node().holder();
        var requirements = advancement.value().requirements();
        var progress = access.halfmasa$progress();
        Predicate<String> isDone = criterion -> {
            var state = progress == null ? null : progress.getCriterion(criterion);
            return state != null && state.isDone();
        };

        total = requirements.size();
        completed = requirements.count(isDone);
        var advancementId = advancement.id();
        boolean singleCriterion = requirements.names().size() == 1;
        List<Row> entries = new ArrayList<>();
        for (List<String> alternatives : requirements.requirements()) {
            boolean grouped = alternatives.size() > 1;
            if (grouped) {
                entries.add(new Row(null, Component.translatable("halfmasa.advancement.any"),
                        alternatives.stream().anyMatch(isDone) ? DONE : PENDING));
            }
            for (String criterion : alternatives) {
                Component label = AdvancementCriterionNames.resolve(advancementId, criterion, singleCriterion,
                        //#if MC >= 26.3
                        ((AdvancementWidgetAccess) widget).halfmasa$display().description());
                        //#else
                        //$$ ((AdvancementWidgetAccess) widget).halfmasa$display().getDescription());
                        //#endif
                if (grouped) {
                    label = Component.literal("  ").append(label);
                }
                entries.add(new Row(criterion, label,
                        isDone.test(criterion) ? DONE : PENDING));
            }
        }
        rows = List.copyOf(entries);
    }

    //#if MC >= 26.1.2
    public void draw(GuiGraphicsExtractor graphics, AdvancementWidget target, int frameRight,
    //#else
    //$$ public void draw(GuiGraphics graphics, AdvancementWidget target, int frameRight,
    //#endif
                     int screenWidth, int screenHeight) {
        drawn = false;
        if (screenWidth < 160 || screenHeight < 110) {
            return;
        }
        read(target);
        if (rows.isEmpty()) {
            return;
        }

        width = Math.min(180, screenWidth - 12);
        visibleRows = Math.min(rows.size(), (screenHeight - 20 - LIST_TOP - 6) / ROW_HEIGHT);
        height = LIST_TOP + visibleRows * ROW_HEIGHT + 6;
        int outside = frameRight + 6;
        x = outside + width <= screenWidth - 4 ? outside : screenWidth - width - 6;
        y = (screenHeight - height) / 2;
        scroll = Math.clamp(scroll, 0, rows.size() - visibleRows);

        var font = Minecraft.getInstance().font;
        double fraction = (double) completed / total;
        //#if MC >= 1.21.8
        graphics.nextStratum();
        //#endif
        graphics.fill(x, y, x + width, y + height, 0xF0202020);
        //#if MC >= 26.1.2
        graphics.outline(x, y, width, height, 0xFF808080);
        //#elseif MC >= 1.21.10
        //$$ graphics.renderOutline(x, y, width, height, 0xFF808080);
        //#else
        //$$ int right = x + width;
        //$$ int bottom = y + height;
        //$$ int border = 0xFF808080;
        //$$ graphics.fill(x, y, right, y + 1, border);
        //$$ graphics.fill(x, bottom - 1, right, bottom, border);
        //$$ graphics.fill(x, y + 1, x + 1, bottom - 1, border);
        //$$ graphics.fill(right - 1, y + 1, right, bottom - 1, border);
        //#endif
        graphics.enableScissor(x + 5, y + 3, x + width - 5, y + height - 3);
        try {
            //#if MC >= 26.3
            graphics.text(font, ((AdvancementWidgetAccess) widget).halfmasa$display().title(), x + 6, y + 6, 0xFFFFD980, true);
            //#elseif MC >= 26.1.2
            //$$ graphics.text(font, ((AdvancementWidgetAccess) widget).halfmasa$display().getTitle(), x + 6, y + 6, 0xFFFFD980, true);
            //#else
            //$$ graphics.drawString(font, ((AdvancementWidgetAccess) widget).halfmasa$display().getTitle(), x + 6, y + 6, 0xFFFFD980, true);
            //#endif
            String status = completed + "/" + total + "  " + NumberFormat.getPercentInstance().format(fraction);
            //#if MC >= 26.1.2
            graphics.text(font, status, x + 6, y + 19, 0xFFFFFFFF, true);
            //#else
            //$$ graphics.drawString(font, status, x + 6, y + 19, 0xFFFFFFFF, true);
            //#endif
            graphics.fill(x + 6, y + 33, x + width - 6, y + 38, 0xFF484848);
            graphics.fill(x + 6, y + 33, x + 6 + (int) ((width - 12) * fraction), y + 38, 0xFF55BB55);
            for (int i = 0; i < visibleRows; i++) {
                Row row = rows.get(scroll + i);
                //#if MC >= 26.1.2
                graphics.text(font, row.label(), x + 6, y + LIST_TOP + i * ROW_HEIGHT, row.color(), true);
                //#else
                //$$ graphics.drawString(font, row.label(), x + 6, y + LIST_TOP + i * ROW_HEIGHT, row.color(), true);
                //#endif
            }
        } finally {
            graphics.disableScissor();
        }
        drawn = true;
    }

    public boolean contains(double mouseX, double mouseY) {
        return drawn && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public boolean scroll(double mouseX, double mouseY, double amount) {
        if (!contains(mouseX, mouseY) || amount == 0) {
            return false;
        }
        scroll = Math.clamp(scroll + (amount < 0 ? 1 : -1), 0, rows.size() - visibleRows);
        return true;
    }

    public String copyTarget(double mouseX, double mouseY) {
        if (!contains(mouseX, mouseY)) {
            return null;
        }
        if (mouseY < y + LIST_TOP) {
            return ((AdvancementWidgetAccess) widget).halfmasa$node().holder().id().toString();
        }
        int row = (int) ((mouseY - y - LIST_TOP) / ROW_HEIGHT);
        return row < visibleRows ? rows.get(scroll + row).criterion() : null;
    }
}
//#endif
