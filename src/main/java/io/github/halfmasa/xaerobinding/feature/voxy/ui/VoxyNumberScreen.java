package io.github.halfmasa.xaerobinding.feature.voxy.ui;

//#if MC == 26.3
import net.caffeinemc.mods.sodium.api.config.option.SteppedValidator;
import net.caffeinemc.mods.sodium.client.config.ConfigManager;
import net.caffeinemc.mods.sodium.client.config.structure.BooleanOption;
import net.caffeinemc.mods.sodium.client.config.structure.IntegerOption;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.NavigableMap;
import java.util.TreeMap;

public final class VoxyNumberScreen extends Screen
{
    private static final Identifier THREADS = Identifier.parse("voxy:thread_count");
    private static final Identifier DISTANCE = Identifier.parse("voxy:render_distance");
    private static final Identifier SUBDIVISION = Identifier.parse("voxy:subdivsize");
    // Both frontends draw the value six pixels left of the hovered slider's ten-pixel track.
    private static final int VALUE_GAP = 6;
    private static final int TRACK_HEIGHT = 10;
    private static final int HIT_PADDING = 2;

    private final Screen parent;
    private final IntegerOption option;
    private final NavigableMap<Integer, Integer> steps = new TreeMap<>();
    private EditBox input;
    private Button confirm;
    private Component hint;
    private Integer selectedStep;

    private VoxyNumberScreen(Screen parent, IntegerOption option)
    {
        super(option.getName());
        this.parent = parent;
        this.option = option;
        // Distance is displayed in chunks and subdivision is logarithmic. Use Voxy's own
        // labels for both directions, preferring the current step if two labels coincide.
        SteppedValidator range = option.getSteppedValidator();
        int current = option.getValidatedValue();
        for (int step = range.min(); step <= range.max(); step += range.step())
        {
            int label = Integer.parseInt(option.formatValue(step).getString());
            if (step == current) this.steps.put(label, step);
            else this.steps.putIfAbsent(label, step);
        }
    }

    public static boolean overValue(IntegerOption option, int sliderX, int sliderY, double x, double y)
    {
        int right = sliderX - VALUE_GAP;
        if (x >= right + HIT_PADDING || y < sliderY - HIT_PADDING || y >= sliderY + TRACK_HEIGHT + HIT_PADDING)
        {
            return false;
        }
        var config = ConfigManager.CONFIG;
        if (config == null || (config.getOption(THREADS) != option && config.getOption(DISTANCE) != option
                && config.getOption(SUBDIVISION) != option && config.getOption(VoxyVideoOptions.CAVE_DEPTH) != option
                && config.getOption(VoxyVideoOptions.PREDICT_THREADS) != option
                && config.getOption(VoxyVideoOptions.PREDICT_DENSITY) != option
                && config.getOption(VoxyVideoOptions.PREDICT_INTERVAL) != option)) return false;
        // Reflect the staged toggle in the same menu without committing it to HalfMasa.
        if (!(config.getOption(VoxyVideoOptions.NUMERIC_INPUT) instanceof BooleanOption enabled)
                || !enabled.getValidatedValue() || !option.isEnabled() || option.shouldHideControl()) return false;
        int width = Minecraft.getInstance().font.width(option.formatValue(option.getValidatedValue()));
        return x >= right - width - HIT_PADDING;
    }

    public static void open(IntegerOption option)
    {
        Minecraft mc = Minecraft.getInstance();
        Screen current = mc.gui.screen();
        if (current != null) mc.gui.setScreen(new VoxyNumberScreen(current, option));
    }

    @Override
    protected void init()
    {
        int x = this.width / 2;
        int y = this.height / 2;
        String value = this.input == null ? this.option.formatValue(this.option.getValidatedValue()).getString()
                                          : this.input.getValue();
        this.input = this.addRenderableWidget(new EditBox(this.font, x - 104, y - 18, 208, 20, this.title));
        this.input.setCentered(true);
        this.confirm = this.addRenderableWidget(Button.builder(CommonComponents.GUI_OK, button -> this.submit())
                .bounds(x - 104, y + 30, 100, 20).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose())
                .bounds(x + 4, y + 30, 100, 20).build());
        this.input.setResponder(this::validate);
        this.input.setValue(value);
        this.input.setHighlightPos(0);
    }

    @Override
    protected void setInitialFocus()
    {
        this.setInitialFocus(this.input);
    }

    private void validate(String text)
    {
        Integer value = !text.isEmpty() && text.length() <= 9 && text.chars().allMatch(c -> c >= '0' && c <= '9')
                ? Integer.valueOf(text) : null;
        this.selectedStep = value == null ? null : this.steps.get(value);
        this.confirm.active = this.selectedStep != null;
        if (!this.confirm.active && value != null && value > this.steps.firstKey() && value < this.steps.lastKey())
        {
            this.hint = Component.translatable("halfmasa.voxy.input.between", this.steps.lowerKey(value), this.steps.higherKey(value));
        }
        else
        {
            this.hint = Component.translatable("halfmasa.voxy.input.range", this.steps.firstKey(), this.steps.lastKey());
        }
    }

    private void submit()
    {
        if (this.selectedStep == null || !this.option.isEnabled()) return;
        this.option.modifyValue(this.selectedStep);
        this.onClose();
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if (this.input.isFocused() && event.isConfirmation())
        {
            this.submit();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose()
    {
        // Constructing a new options screen resets all of Sodium's pending changes.
        this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, this.height / 2 - 42, 0xFFFFFFFF);
        graphics.centeredText(this.font, this.hint, this.width / 2, this.height / 2 + 10,
                this.confirm.active ? 0xFFCCCCCC : 0xFFFF7777);
    }
}
//#endif
