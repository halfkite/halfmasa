package io.github.halfmasa.xaerobinding.gui;

import fi.dy.masa.malilib.gui.button.IButtonActionListener;
import net.minecraft.client.Minecraft;

import fi.dy.masa.malilib.config.IConfigBase;
import fi.dy.masa.malilib.config.IConfigResettable;
import fi.dy.masa.malilib.config.options.ConfigBoolean;
import fi.dy.masa.malilib.gui.GuiConfigsBase.ConfigOptionWrapper;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
//#if MC >= 1.21.1
import fi.dy.masa.malilib.gui.button.ConfigButtonKeybind;
import fi.dy.masa.malilib.gui.button.ConfigButtonOptionList;
//#endif
import fi.dy.masa.malilib.gui.interfaces.IConfigInfoProvider;
import fi.dy.masa.malilib.gui.interfaces.IKeybindConfigGui;
import fi.dy.masa.malilib.gui.widgets.WidgetConfigOption;
//#if MC >= 1.21.1
import fi.dy.masa.malilib.gui.widgets.WidgetKeybindSettings;
//#endif
import fi.dy.masa.malilib.gui.widgets.WidgetListConfigOptionsBase;
import fi.dy.masa.malilib.hotkeys.IHotkey;
//#if MC >= 26.4
import fi.dy.masa.malilib.hotkeys.KeyAction;
import fi.dy.masa.malilib.hotkeys.KeybindMulti;
import io.github.halfmasa.xaerobinding.favorites.MasaFavoritesScreen;
//#endif
import fi.dy.masa.malilib.util.StringUtils;

import io.github.halfmasa.xaerobinding.config.ActionHotkey;
import io.github.halfmasa.xaerobinding.config.ActionConfig;
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.config.ConfigGroupHeader;
import io.github.halfmasa.xaerobinding.feature.CustomConfigGroupStore;
//#if MC >= 26.3
//#endif
//#if MC >= 1.21.1
import fi.dy.masa.malilib.gui.GuiBase;
//#if MC >= 1.21.11
import fi.dy.masa.malilib.render.GuiContext;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
import io.github.halfmasa.xaerobinding.compat.MinecraftClientCompat;
//#endif

public final class ActionConfigOptionWidget extends WidgetConfigOption
{
    private static final int TRIGGER_WIDTH = 60;
    private static final int EXPAND_BUTTON_WIDTH = 18;
    private static final int EXPAND_BUTTON_LEFT_OFFSET = -6;
    private static final int CHILD_INDENT = 28;
    private static final int RESET_BUTTON_GAP = 5;
    private static final int MALILIB_RESET_BUTTON_GAP = 2;
    // Value-column width used by MaLiLib's addBooleanAndHotkeyWidgets.
    private static final int MALILIB_BOOLEAN_CONTROL_WIDTH = 60;
    private static final int MALILIB_KEYBIND_SETTINGS_WIDTH = 20;
    private static final int INLINE_RESET_WIDTH = 58;
    private static final int INLINE_CONTROL_GAP = 4;
    private static final int GROUP_BUTTON_WIDTH = 18;
    private static final int GROUP_BUTTON_GAP = 2;
    private final ActionConfigListWidget actionList;
    private final ConfigExpansionProvider expansionProvider;
    private boolean inlineNumericLayout;

    //#if MC >= 1.21.1
    public static int getLeadingControlOverhang()
    {
        return Math.max(0, -EXPAND_BUTTON_LEFT_OFFSET);
    }

    public int getFavoriteGroupControlsWidth(IConfigBase config)
    {
        if (this.host instanceof io.github.halfmasa.xaerobinding.favorites.MasaFavoritesScreen ||
                !Configs.CUSTOM_CONFIG_GROUPS.getBooleanValue() || !isCustomGroupCandidate(config)) return 0;
        return 4 * GROUP_BUTTON_WIDTH + 3 * GROUP_BUTTON_GAP + 4;
    }
    //#endif

    public ActionConfigOptionWidget(
            int x,
            int y,
            int width,
            int height,
            int labelWidth,
            int configWidth,
            ConfigOptionWrapper wrapper,
            int listIndex,
            IKeybindConfigGui host,
            WidgetListConfigOptionsBase<?, ?> parent,
            ActionConfigListWidget actionList,
            ConfigExpansionProvider expansionProvider)
    {
        super(x, y, width, height, labelWidth, configWidth, wrapper, listIndex, host, parent);
        this.actionList = actionList;
        this.expansionProvider = expansionProvider;
    }

    @Override
    protected void addConfigComment(int x, int y, int width, int height, String comment)
    {
        int screenWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        super.addConfigComment(x, y, width, height, wrapComment(comment, Math.max(1, screenWidth - 16)));
    }

    private static String wrapComment(String comment, int maxWidth)
    {
        StringBuilder wrapped = new StringBuilder(comment.length() + 16);
        String[] paragraphs = comment.split("\\n", -1);
        for (int paragraphIndex = 0; paragraphIndex < paragraphs.length; paragraphIndex++)
        {
            String remaining = paragraphs[paragraphIndex];
            while (!remaining.isEmpty() && Minecraft.getInstance().font.width(remaining) > maxWidth)
            {
                String fitted = Minecraft.getInstance().font.plainSubstrByWidth(remaining, maxWidth);
                int split = preferredBreak(fitted);
                if (split <= 0)
                {
                    split = remaining.offsetByCodePoints(0, 1);
                }
                wrapped.append(remaining, 0, split).append('\n');
                remaining = remaining.substring(split).stripLeading();
            }
            wrapped.append(remaining);
            if (paragraphIndex + 1 < paragraphs.length)
            {
                wrapped.append('\n');
            }
        }
        return wrapped.toString();
    }

    private static int preferredBreak(String fitted)
    {
        int minimum = fitted.length() / 2;
        for (int index = fitted.length() - 1; index >= minimum; index--)
        {
            if (Character.isWhitespace(fitted.charAt(index)))
            {
                return index + 1;
            }
        }
        return fitted.length();
    }

    @Override
    protected ButtonGeneric createResetButton(int x, int y, IConfigResettable config)
    {
        if (config == Configs.CUSTOM_SAVES_PATHS)
        {
            return new DisabledResetButton(x, y);
        }
        ButtonGeneric reset = super.createResetButton(x, y, config);
        if (this.inlineNumericLayout)
        {
            reset.setWidth(INLINE_RESET_WIDTH);
        }
        return reset;
    }

    //#if MC >= 26.4
    // MagicLib adds this control only when the parent is its own MagicConfigGui.
    @Override
    protected void addHotkeyConfigElements(int x, int y, int width, String name, IHotkey hotkey)
    {
        if (this.host instanceof MasaFavoritesScreen && isMagicAction(hotkey)
                && hotkey.getKeybind() instanceof KeybindMulti binding)
        {
            int gap = MALILIB_RESET_BUTTON_GAP;
            int triggerWidth = (width - MALILIB_KEYBIND_SETTINGS_WIDTH - 2 * gap) / 2;
            if (triggerWidth > 0)
            {
                ButtonGeneric trigger = new ButtonGeneric(x, y, triggerWidth, 20,
                        StringUtils.translate("halfmasa.gui.trigger"));
                this.addButton(trigger, (IButtonActionListener) (button, mouseButton) -> triggerMagicAction(binding));
                x += triggerWidth + gap;
                width -= triggerWidth + gap;
            }
        }
        super.addHotkeyConfigElements(x, y, width, name, hotkey);
    }

    private static boolean isMagicAction(IHotkey hotkey)
    {
        // MagicLib is optional. Its switch variant inherits the plain hotkey but has a value control.
        for (Class<?> type = hotkey.getClass(); type != null; type = type.getSuperclass())
        {
            switch (type.getName())
            {
                case "top.hendrixshen.magiclib.impl.malilib.config.option.MagicConfigHotkeyWithSwitch": return false;
                case "top.hendrixshen.magiclib.impl.malilib.config.option.MagicConfigHotkey": return true;
            }
        }
        return false;
    }

    private static void triggerMagicAction(KeybindMulti binding)
    {
        var callback = binding.getCallback();
        if (callback == null) return;
        KeyAction mode = binding.getSettings().getActivateOn();
        if (mode == KeyAction.PRESS || mode == KeyAction.BOTH) callback.onKeyAction(KeyAction.PRESS, binding);
        if (mode == KeyAction.RELEASE || mode == KeyAction.BOTH) callback.onKeyAction(KeyAction.RELEASE, binding);
    }
    //#endif

    //#if MC >= 1.21.10
    @Override
    protected void addConfigOption(int x, int y, int labelWidth, int configWidth, IConfigBase config)
    //#else
    //$$ @Override
    //$$ protected void addConfigOption(int x, int y, float zLevel, int labelWidth, int configWidth, IConfigBase config)
    //#endif
    {
        ConfigExpansionProvider provider = this.getExpansionProvider();
        if (provider.isExpandedChild(config))
        {
            x += CHILD_INDENT;
            labelWidth = Math.max(20, labelWidth - CHILD_INDENT);
        }

        ConfigBoolean expansion = provider.getExpansionConfig(config);
        //#if MC >= 1.21.1
        if (!Configs.CUSTOM_CONFIG_GROUPS.getBooleanValue() && Configs.getExpansionParent(config) == Configs.BOSS_BAR_MERGE)
        {
            x += CHILD_INDENT;
            labelWidth = Math.max(20, labelWidth - CHILD_INDENT);
        }
        //#endif
        int expandButtonX = x + EXPAND_BUTTON_LEFT_OFFSET;
        x += EXPAND_BUTTON_WIDTH;
        labelWidth = Math.max(20, labelWidth - EXPAND_BUTTON_WIDTH);

        //#if MC >= 1.21.1
        if (config == Configs.KEYBIND_IGNORED_KEYS)
        {
            this.addIgnoredKeysOption(x, y, labelWidth, configWidth, config);
            this.addExpandButton(expandButtonX, y, config, expansion);
            this.addCustomGroupControls(config, y + 1);
            return;
        }
        //#endif

        if (config instanceof ConfigGroupHeader header)
        {
            //#if MC >= 1.21.1
            if (this.host instanceof io.github.halfmasa.xaerobinding.favorites.MasaFavoritesScreen favorites)
            {
                ConfigBoolean open = header.getExpansion();
                var toggle = new ButtonGeneric(expandButtonX, y + 1, EXPAND_BUTTON_WIDTH, 20,
                        open.getBooleanValue() ? "[-]" : "[+]");
                this.addButton(toggle, (IButtonActionListener) (button, mouse) -> {
                    if (mouse != io.github.halfmasa.xaerobinding.favorites.MasaFavoriteButton.LEFT_MOUSE) return;
                    this.parent.applyPendingModifications();
                    favorites.session().saveChanges();
                    open.setBooleanValue(!open.getBooleanValue());
                    io.github.halfmasa.xaerobinding.favorites.MasaFavoritesLayout.INSTANCE.requestRefresh();
                });
                this.addLabel(x, y + 7, labelWidth, 8, 0xFFFFFFFF, config.getConfigGuiDisplayName());
                if (io.github.halfmasa.xaerobinding.favorites.MasaFavoritesScreen.canJumpToSource())
                    this.addWidget(favorites.sourceButton(header.getName(), null, x + labelWidth + 10, y + 1,
                            -1, StringUtils.translate("halfmasa.gui.favorites.open_source")));
                return;
            }
            //#endif
            this.addLabel(x, y + 7, labelWidth, 8, 0xFFFFFFFF, config.getConfigGuiDisplayName());
            this.addExpandButton(expandButtonX, y, config, expansion);
            return;
        }

        if (config instanceof ActionConfig action)
        {
            this.addActionConfig(x, y, labelWidth, configWidth, action, expansion, expandButtonX);
            return;
        }

        if (!(config instanceof ActionHotkey actionHotkey))
        {
            IConfigBase inlineCompanion = provider.getInlineCompanion(config);
            if (inlineCompanion instanceof IHotkey inlineHotkey)
            {
                this.addInlineCompanion(x, y,
                        //#if MC < 1.21.10
                        //$$ zLevel,
                        //#endif
                        labelWidth, configWidth, config, inlineHotkey);
                this.addExpandButton(expandButtonX, y, config, expansion);
                this.addCustomGroupControls(config, y + 1);
                return;
            }
            //#if MC >= 1.21.10
            super.addConfigOption(x, y, labelWidth, configWidth, config);
            //#else
            //$$ super.addConfigOption(x, y, zLevel, labelWidth, configWidth, config);
            //#endif
            this.addExpandButton(expandButtonX, y, config, expansion);
            this.addCustomGroupControls(config, y + 1);
            return;
        }

        y += 1;
        this.addLabel(x, y + 7, labelWidth, 8, 0xFFFFFFFF, config.getConfigGuiDisplayName());
        this.addExpandButton(expandButtonX, y, config, expansion);

        IConfigInfoProvider infoProvider = this.host.getHoverInfoProvider();
        String comment = infoProvider != null ? infoProvider.getHoverInfo(config) : config.getComment();
        if (comment != null)
        {
            this.addConfigComment(x, y + 5, labelWidth, 12, comment);
        }

        x += labelWidth + 10;
        String triggerText = StringUtils.translate("halfmasa.gui.trigger");
        ButtonGeneric trigger = new ButtonGeneric(
                x,
                y,
                TRIGGER_WIDTH,
                20,
                "");
        this.addButton(trigger, (IButtonActionListener) (button, mouseButton) -> actionHotkey.trigger());
        this.addLabel(
                x + (TRIGGER_WIDTH - this.getStringWidth(triggerText)) / 2,
                y + 7,
                TRIGGER_WIDTH,
                8,
                0xFFFFFFFF,
                triggerText);

        int hotkeyX = x + TRIGGER_WIDTH + 2;
        int hotkeyWidth = configWidth - TRIGGER_WIDTH - 2;
        this.addHotkeyConfigElements(hotkeyX, y, hotkeyWidth, config.getName(), actionHotkey);
        this.addCustomGroupControls(config, y);
    }

    //#if MC >= 1.21.1
    private void addIgnoredKeysOption(int x, int y, int labelWidth, int configWidth, IConfigBase config)
    {
        this.addLabel(x, y + 7, labelWidth, 8, 0xFFFFFFFF, config.getConfigGuiDisplayName());
        this.addConfigComment(x, y + 5, labelWidth, 12, config.getComment());
        int controlsX = x + labelWidth + 10;
        int keyboardWidth = Math.min(86, Math.max(50, configWidth / 3));
        int valueWidth = Math.max(10, configWidth - keyboardWidth - 4);
        Runnable open = () -> GuiBase.openGui(new IgnoredKeysScreen(MinecraftClientCompat.getScreen(this.mc)));
        this.addButton(new IgnoredKeysValueButton(controlsX, y + 1, valueWidth), (IButtonActionListener) (button, mouseButton) -> open.run());
        this.addButton(new ButtonGeneric(controlsX + valueWidth + 4, y + 1, keyboardWidth, 20,
                StringUtils.translate("halfmasa.gui.ignored_keys.open")), (IButtonActionListener) (button, mouseButton) -> open.run());
        this.addButton(this.createResetButton(controlsX + configWidth + MALILIB_RESET_BUTTON_GAP, y + 1, Configs.KEYBIND_IGNORED_KEYS),
                (IButtonActionListener) (button, mouseButton) -> {
                    Configs.KEYBIND_IGNORED_KEYS.resetToDefault();
                    new Configs().save();
                    if (MinecraftClientCompat.getScreen(this.mc) instanceof GuiBase gui) gui.initGui();
                });
    }

    private static final class IgnoredKeysValueButton extends ButtonGeneric
    {
        private IgnoredKeysValueButton(int x, int y, int width)
        {
            super(x, y, width, 20, "");
        }

        @Override
        //#if MC >= 1.21.11
        //#if MC >= 26.4
        //$$ public void render(GuiContext graphics, boolean selected)
        //#else
        public void render(GuiContext graphics, int mouseX, int mouseY, boolean selected)
        //#endif
        //#elseif MC >= 1.21.8
        //$$ public void render(GuiGraphics graphics, int mouseX, int mouseY, boolean selected)
        //#else
        //$$ public void render(int mouseX, int mouseY, boolean selected, GuiGraphics graphics)
        //#endif
        {
            //#if MC >= 26.4
            //$$ int mouseX = graphics.mouseX();
            //$$ int mouseY = graphics.mouseY();
            //#endif
            String names = KeymapInputNames.names(Configs.KEYBIND_IGNORED_KEYS.getStringValue());
            this.setDisplayString(Minecraft.getInstance().font.plainSubstrByWidth(names, Math.max(1, this.width - 8)));
            this.setHoverStrings(names, StringUtils.translate("halfmasa.gui.ignored_keys.open"));
            //#if MC >= 1.21.8
            //#if MC >= 26.4
            //$$ super.render(graphics, selected);
            //#else
            super.render(graphics, mouseX, mouseY, selected);
            //#endif
            //#else
            //$$ super.render(mouseX, mouseY, selected, graphics);
            //#endif
        }
    }
    //#endif

    private void addInlineCompanion(
            int x, int y,
            //#if MC < 1.21.10
            //$$ float zLevel,
            //#endif
            int labelWidth, int configWidth, IConfigBase config, IHotkey companion)
    {
        //#if MC >= 26.3
        if (config == Configs.ITEM_AGGREGATION_COUNT_DISPLAY || config == Configs.ENTITY_AGGREGATION_COUNT_DISPLAY
                || config == Configs.ITEM_DESPAWN_DISPLAY)
        {
            this.addOptionListHotkeyRow(x, y, labelWidth, configWidth,
                    (fi.dy.masa.malilib.config.options.ConfigOptionList) config, companion);
            return;
        }
        //#endif
        //#if MC >= 1.21.1
        if (config == Configs.ENTITY_RENDER_DISABLE_MODE)
        {
            this.addOptionListHotkeyRow(x, y, labelWidth, configWidth, Configs.ENTITY_RENDER_DISABLE_MODE, companion);
            return;
        }
        if (config == Configs.AUTO_EAT_SOURCE)
        {
            this.addOptionListHotkeyRow(x, y, labelWidth, configWidth, Configs.AUTO_EAT_SOURCE, companion);
            return;
        }
        //#endif
        //#if MC >= 1.21.1
        if (config == Configs.ENTITY_GLOW_MODE)
        {
            this.addEntityGlowModeRow(x, y, labelWidth, configWidth, companion);
            return;
        }
        //#endif
        int hotkeyWidth = Math.min(230, Math.max(120, configWidth / 3));
        int resetAreaWidth = INLINE_RESET_WIDTH + 2 + INLINE_CONTROL_GAP;
        int valueWidth = Math.max(80, configWidth - hotkeyWidth - resetAreaWidth);
        this.inlineNumericLayout = true;
        //#if MC >= 1.21.10
        try
        {
            super.addConfigOption(x, y, labelWidth, valueWidth, config);
        }
        finally
        {
            this.inlineNumericLayout = false;
        }
        //#else
        //$$ try
        //$$ {
        //$$     super.addConfigOption(x, y, zLevel, labelWidth, valueWidth, config);
        //$$ }
        //$$ finally
        //$$ {
        //$$     this.inlineNumericLayout = false;
        //$$ }
        //#endif

        // MaLiLib offsets the value controls past the label inside addConfigOption.
        int controlsX = x + labelWidth + 10;
        int hotkeyX = controlsX + valueWidth + 2 + INLINE_RESET_WIDTH + INLINE_CONTROL_GAP;
        int remainingWidth = Math.max(44, configWidth - valueWidth - resetAreaWidth);
        this.addHotkeyConfigElements(hotkeyX, y + 1, remainingWidth,
                companionName(companion), companion);
    }

    //#if MC >= 1.21.1
    private void addEntityGlowModeRow(int x, int y, int labelWidth, int configWidth, IHotkey companion)
    {
        this.addOptionListHotkeyRow(x, y, labelWidth, configWidth, Configs.ENTITY_GLOW_MODE, companion);
    }

    private void addOptionListHotkeyRow(int x, int y, int labelWidth, int configWidth,
            fi.dy.masa.malilib.config.options.ConfigOptionList config, IHotkey companion)
    {
        this.addLabel(x, y + 8, labelWidth, 8, 0xFFFFFFFF,
                config.getConfigGuiDisplayName());
        if (config == Configs.ENTITY_RENDER_DISABLE_MODE)
            this.addConfigComment(x, y + 5, labelWidth, 12, config.getComment());
        int controlsX = x + labelWidth + 10;
        //#if MC >= 1.21.1
        int modeWidth = Math.min(MALILIB_BOOLEAN_CONTROL_WIDTH,
                Math.max(1, (configWidth - MALILIB_RESET_BUTTON_GAP) / 2));
        int hotkeyWidth = Math.max(1, configWidth - modeWidth - MALILIB_RESET_BUTTON_GAP * 2 - MALILIB_KEYBIND_SETTINGS_WIDTH);
        //#else
        //$$ int resetWidth = INLINE_RESET_WIDTH;
        //$$ int available = Math.max(100, configWidth - resetWidth - 8);
        //$$ int modeWidth = Math.max(62, available / 2);
        //$$ int hotkeyWidth = Math.max(36, available - modeWidth - 2);
        //#endif
        ButtonGeneric modeButton;
        boolean forwardClicks = config == Configs.AUTO_EAT_SOURCE;
        //#if MC >= 26.3
        forwardClicks |= config == Configs.ITEM_AGGREGATION_COUNT_DISPLAY || config == Configs.ENTITY_AGGREGATION_COUNT_DISPLAY
                || config == Configs.ITEM_DESPAWN_DISPLAY;
        //#endif
        modeButton = forwardClicks ? new ForwardOptionButton(controlsX, y + 1, modeWidth, config)
                : new ConfigButtonOptionList(controlsX, y + 1, modeWidth, 20, config);
        if (config == Configs.ENTITY_RENDER_DISABLE_MODE)
            modeButton.setHoverStrings(wrapComment(config.getComment(), Math.max(1,
                    this.mc.getWindow().getGuiScaledWidth() - 16)).split("\n"));
        this.addButton(modeButton, this.host.getButtonPressListener());
        ConfigButtonKeybind hotkeyButton = new ConfigButtonKeybind(controlsX + modeWidth + 2,
                y + 1, hotkeyWidth, 20, companion.getKeybind(), this.host);
        this.addButton(hotkeyButton, this.host.getButtonPressListener());
        //#if MC >= 1.21.1
        this.addWidget(new WidgetKeybindSettings(controlsX + modeWidth + MALILIB_RESET_BUTTON_GAP + hotkeyWidth + MALILIB_RESET_BUTTON_GAP,
                y + 1, MALILIB_KEYBIND_SETTINGS_WIDTH, 20, companion.getKeybind(), companionName(companion),
                this.parent, this.host.getDialogHandler()));
        this.host.addKeybindChangeListener(hotkeyButton::updateDisplayString);
        ButtonGeneric reset = this.createResetButton(controlsX + configWidth + MALILIB_RESET_BUTTON_GAP,
                y + 1, config);
        reset.setEnabled(true);
        //#else
        //$$ ButtonGeneric reset = new ButtonGeneric(controlsX + modeWidth + hotkeyWidth + 6,
        //$$         y + 1, resetWidth, 20, StringUtils.translate("malilib.gui.button.reset.caps"));
        //#endif
        this.addButton(reset, (IButtonActionListener) (button, mouseButton) -> {
            config.resetToDefault();
            companion.getKeybind().resetToDefault();
            modeButton.updateDisplayString();
            hotkeyButton.updateDisplayString();
        });
    }
    //#endif

    //#if MC >= 1.21.1
    /** Clicks follow the same forward order as the corresponding hotkey. */
    private static final class ForwardOptionButton extends ButtonGeneric
    {
        private final fi.dy.masa.malilib.config.options.ConfigOptionList config;

        private ForwardOptionButton(int x, int y, int width, fi.dy.masa.malilib.config.options.ConfigOptionList config)
        {
            super(x, y, width, 20, "");
            this.config = config;
            this.updateDisplayString();
        }

        //#if MC >= 1.21.10
        @Override protected boolean onMouseClickedImpl(net.minecraft.client.input.MouseButtonEvent event, boolean activeGui)
        //#else
        //$$ @Override protected boolean onMouseClickedImpl(int mouseX, int mouseY, int button)
        //#endif
        {
            this.config.setOptionListValue(this.config.getOptionListValue().cycle(true));
            this.updateDisplayString();
            //#if MC >= 1.21.10
            return super.onMouseClickedImpl(event, activeGui);
            //#else
            //$$ return super.onMouseClickedImpl(mouseX, mouseY, button);
            //#endif
        }

        @Override public void updateDisplayString()
        {
            this.displayString = this.config.getOptionListValue().getDisplayName();
        }
    }
    //#endif

    private static String companionName(IHotkey companion)
    {
        return companion instanceof IConfigBase config ? config.getName() : "flyPreset";
    }

    private void addActionConfig(
            int x,
            int y,
            int labelWidth,
            int configWidth,
            ActionConfig action,
            ConfigBoolean expansion,
            int expandButtonX)
    {
        y += 1;
        this.addLabel(x, y + 7, labelWidth, 8, 0xFFFFFFFF, action.getConfigGuiDisplayName());
        this.addExpandButton(expandButtonX, y, action, expansion);

        IConfigInfoProvider infoProvider = this.host.getHoverInfoProvider();
        String comment = infoProvider != null ? infoProvider.getHoverInfo(action) : action.getComment();
        if (comment != null)
        {
            this.addConfigComment(x, y + 5, labelWidth, 12, comment);
        }

        var buttons = action.getButtons();
        int buttonX = x + labelWidth + 10;
        int buttonAreaX = buttonX;
        int gap = 2;
        int buttonWidth = buttons.size() == 1
                ? configWidth
                : Math.max(40, (configWidth - gap * (buttons.size() - 1)) / buttons.size());
        for (ActionConfig.ActionButton actionButton : buttons)
        {
            ButtonGeneric button = new ButtonGeneric(
                    buttonX,
                    y,
                    buttonWidth,
                    20,
                    StringUtils.translate(actionButton.translationKey()));
            this.addButton(button, (pressed, mouseButton) -> actionButton.trigger());
            buttonX += buttonWidth + gap;
        }

        DisabledResetButton reset = new DisabledResetButton(
                //#if MC >= 1.21.1
                buttonAreaX + configWidth + MALILIB_RESET_BUTTON_GAP,
                //#else
                //$$ buttonAreaX + configWidth + RESET_BUTTON_GAP,
                //#endif
                y);
        this.addButton(reset, (IButtonActionListener) (button, mouseButton) -> {});
        this.addCustomGroupControls(action, y);
    }

    private void addCustomGroupControls(IConfigBase config, int y)
    {
        //#if MC >= 1.21.1
        if (this.host instanceof io.github.halfmasa.xaerobinding.favorites.MasaFavoritesScreen) return;
        //#endif
        if (!Configs.CUSTOM_CONFIG_GROUPS.getBooleanValue() || !isCustomGroupCandidate(config))
        {
            return;
        }

        String source = this.getExpansionProvider().getConfigSource();
        int right = this.getX() + this.getWidth() - 4;
        //#if MC >= 1.21.1
        if (io.github.halfmasa.xaerobinding.favorites.MasaFavoriteButton.isShown(this.host) &&
                !io.github.halfmasa.xaerobinding.favorites.MasaFavoritePosition.isLeft())
            right -= io.github.halfmasa.xaerobinding.favorites.MasaFavoriteButton.space();
        //#endif
        int downX = right - GROUP_BUTTON_WIDTH;
        int upX = downX - GROUP_BUTTON_GAP - GROUP_BUTTON_WIDTH;
        int minusX = upX - GROUP_BUTTON_GAP - GROUP_BUTTON_WIDTH;
        int plusX = minusX - GROUP_BUTTON_GAP - GROUP_BUTTON_WIDTH;
        this.addGroupButton(plusX, y, "+", "halfmasa.gui.custom_groups.add_to_group",
                () -> CustomConfigGroupScreen.openGroupPicker(this.mc, this.host instanceof net.minecraft.client.gui.screens.Screen
                        ? (net.minecraft.client.gui.screens.Screen) this.host : null, source, config.getName()));
        this.addGroupButton(minusX, y, "-", "halfmasa.gui.custom_groups.remove_from_group",
                () -> {
                    CustomConfigGroupStore.getInstance().removeConfig(source, config.getName());
                    this.actionList.refreshExpandedConfigs();
                });
        this.addGroupButton(upX, y, "\u2191", "halfmasa.gui.custom_groups.move_up",
                () -> {
                    CustomConfigGroupStore.getInstance().moveConfig(source, config.getName(), -1);
                    this.actionList.refreshExpandedConfigs();
                });
        this.addGroupButton(downX, y, "\u2193", "halfmasa.gui.custom_groups.move_down",
                () -> {
                    CustomConfigGroupStore.getInstance().moveConfig(source, config.getName(), 1);
                    this.actionList.refreshExpandedConfigs();
                });
    }

    private void addGroupButton(int x, int y, String label, String tooltipKey, Runnable action)
    {
        ButtonGeneric button = new ButtonGeneric(x, y, GROUP_BUTTON_WIDTH, 20, label,
                StringUtils.translate(tooltipKey));
        this.addButton(button, (IButtonActionListener) (clicked, mouseButton) -> action.run());
    }

    private static boolean isCustomGroupCandidate(IConfigBase config)
    {
        return !(config instanceof ConfigGroupHeader) && config != null &&
                !config.getName().endsWith("Expanded") && Configs.getExpansionParent(config) == null;
    }

    private void addExpandButton(
            int x,
            int y,
            IConfigBase config,
            ConfigBoolean expansion)
    {
        if (expansion == null)
        {
            return;
        }

        String label = expansion.getBooleanValue() ? "[-]" : "[+]";
        ButtonGeneric expand = new ButtonGeneric(
                x,
                y + 2,
                EXPAND_BUTTON_WIDTH,
                18,
                label,
                StringUtils.translate("halfmasa.gui.expand_settings"))
                .setRenderDefaultBackground(false);
        this.addButton(expand, (IButtonActionListener) (button, mouseButton) -> {
            expansion.setBooleanValue(!expansion.getBooleanValue());
            this.expansionProvider.onExpansionChanged(config, expansion.getBooleanValue());
            this.actionList.refreshExpandedConfigs();
        });
    }

    private ConfigExpansionProvider getExpansionProvider()
    {
        if (this.expansionProvider != null)
        {
            return this.expansionProvider;
        }
        if (this.parent instanceof ActionConfigListWidget list)
        {
            return list.getExpansionProvider();
        }
        return HalfMasaConfigExpansionProvider.INSTANCE;
    }

    private static final class DisabledResetButton extends ButtonGeneric
    {
        private DisabledResetButton(int x, int y)
        {
            super(x, y, -1, 20, StringUtils.translate("malilib.gui.button.reset.caps"));
            super.setEnabled(false);
        }

        @Override
        public void setEnabled(boolean enabled)
        {
            super.setEnabled(false);
        }
    }
}
