package io.github.halfmasa.xaerobinding.feature.voxy.predict;

//#if MC == 26.3
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** Keep custom inputs, especially the world seed, out of chat history and command suggestions. */
final class PredictionInputScreen extends Screen
{
    private final Screen parent;
    private final Consumer<String> apply;
    private final Component hint;
    private final String initial;
    private EditBox field;
    private Component error;

    PredictionInputScreen(Screen parent, String name, String initial, Consumer<String> apply)
    {
        super(PredictionPanel.text(name));
        this.parent = parent;
        this.apply = apply;
        this.hint = PredictionPanel.text(name + ".input");
        this.initial = initial;
    }

    @Override
    protected void init()
    {
        int x = this.width / 2, y = this.height / 2;
        String value = field == null ? initial : field.getValue();
        field = addRenderableWidget(new EditBox(font, x - 132, y - 16, 264, 20, title));
        field.setMaxLength(128);
        field.setCentered(true);
        field.setValue(value);
        field.setHighlightPos(0);
        field.setResponder(v -> error = null);
        addRenderableWidget(Button.builder(CommonComponents.GUI_OK, b -> submit()).bounds(x - 132, y + 34, 128, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(x + 4, y + 34, 128, 20).build());
    }

    @Override
    protected void setInitialFocus()
    {
        setInitialFocus(field);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if (!field.isFocused() || !event.isConfirmation()) return super.keyPressed(event);
        submit();
        return true;
    }

    private void submit()
    {
        try
        {
            apply.accept(field.getValue().strip());
        }
        catch (IllegalArgumentException e)
        {
            error = PredictionPanel.text(e.getMessage());
            return;
        }
        onClose();
        PredictionPanel.show();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, height / 2 - 40, 0xFFFFFFFF);
        graphics.centeredText(font, error == null ? hint : error, width / 2, height / 2 + 12,
                error == null ? 0xFFCCCCCC : 0xFFFF7777);
    }
}
//#endif
