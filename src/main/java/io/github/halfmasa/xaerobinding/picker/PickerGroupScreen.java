package io.github.halfmasa.xaerobinding.picker;

import com.google.gson.JsonParseException;
import fi.dy.masa.malilib.config.gui.ButtonPressDirtyListenerSimple;
import fi.dy.masa.malilib.config.options.ConfigHotkey;
import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.malilib.gui.GuiConfigsBase.ConfigOptionWrapper;
import fi.dy.masa.malilib.gui.GuiStringListEdit;
import fi.dy.masa.malilib.gui.GuiTextFieldGeneric;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import fi.dy.masa.malilib.gui.button.IButtonActionListener;
import fi.dy.masa.malilib.gui.button.ConfigButtonKeybind;
import fi.dy.masa.malilib.gui.interfaces.IConfigInfoProvider;
import fi.dy.masa.malilib.gui.interfaces.IKeybindConfigGui;
import io.github.halfmasa.xaerobinding.XaeroWorldBinding;
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.mixin.RegistryPickerStringEditorAccessor;
import io.github.halfmasa.xaerobinding.picker.PickerGroups.Group;
import io.github.halfmasa.xaerobinding.picker.PickerGroups.Row;
import java.io.IOException;
import java.util.*;
import fi.dy.masa.malilib.gui.widgets.WidgetListStringListEdit;
import fi.dy.masa.malilib.gui.widgets.WidgetStringListEditEntry;
import fi.dy.masa.malilib.gui.interfaces.IConfigGui;
import fi.dy.masa.malilib.config.options.ConfigStringList;
//#if MC >= 1.21.11
import fi.dy.masa.malilib.render.GuiContext;
//#endif
import fi.dy.masa.malilib.render.RenderUtils;
//#if MC >= 26.1
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.CommonComponents;
//#if MC >= 1.21.10
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//#endif
import net.minecraft.network.chat.Component;
//#if MC >= 26.3
import fi.dy.masa.malilib.util.input.ScanCodes;
//#else
//$$ import org.lwjgl.glfw.GLFW;
//#endif

public final class PickerGroupScreen extends GuiStringListEdit implements IKeybindConfigGui {
    private final PickerGroups draft;
    private final Set<RegistryIndex.Kind> kinds;
    private final Map<Group,ConfigHotkey> bindings = new IdentityHashMap<>();
    private final List<Runnable> listeners = new ArrayList<>();
    private final ButtonPressDirtyListenerSimple dirty = new ButtonPressDirtyListenerSimple();
    private final List<Line> lines = new ArrayList<>();
    private final List<Group> rowGroups = new ArrayList<>();
    private record Line(Group group, Row row, int index) {}
    private ConfigButtonKeybind recording;
    private String error = "";
    private int scroll;
    private Group focusName;
    private GroupList current;
    private boolean presets;

    private boolean offersPresets() {
        return draft.owner == Configs.BLOCK_RENDER_BLACKLIST || draft.owner == Configs.BLOCK_RENDER_WHITELIST;
    }
    private boolean rebuild;
    private Line moving;

    private Object reveal;

    public static Screen wrap(GuiStringListEdit editor) {
        var access = (RegistryPickerStringEditorAccessor) editor;
        if (!PickerGroups.enabled() || access.halfmasa$pickerDialogHandler() != null ||
                access.halfmasa$pickerConfigGui() == null) return editor;
        String mod = access.halfmasa$pickerConfigGui().getModId();
        var owner = editor.getConfig();
        if (owner instanceof PickerEditList || mod == null || !PickerGroups.supports(mod, owner)) return editor;
        try {
            return new PickerGroupScreen(editor.getParent(), access.halfmasa$pickerConfigGui(), new PickerGroups(mod, owner));
        } catch (IOException | JsonParseException e) {
            XaeroWorldBinding.LOGGER.error("Cannot read groups for {}", owner.getName(), e);
            return editor;
        }
    }

    private PickerGroupScreen(Screen parent, IConfigGui gui, PickerGroups draft) {
        super(new ConfigStringList(draft.owner.getName(), draft.owner.getDefaultStrings()), gui, null, parent);
        this.draft = draft;
        kinds = PickerPolicy.kinds(draft.mod, draft.owner);
        setTitle(fi.dy.masa.malilib.util.StringUtils.translate("malilib.gui.title.string_list_edit",
                draft.owner.getConfigGuiDisplayName()));

    }

    private static String tr(String id, Object... args) {
        return Component.translatable("halfmasa.picker.group." + id, args).getString();
    }

    private String label(Group group) {
        return group == draft.loose ? tr("loose") : group.name;
    }

    private ConfigHotkey binding(Group group) {
        return bindings.computeIfAbsent(group, g -> {
            var key = new ConfigHotkey("pickerGroupDraft", "");
            //#if MC >= 1.21.11
            key.setHotkeyStringValue(g.key);
            //#else
            //$$ key.setValueFromString(g.key);
            //#endif
            return key;
        });
    }

    @Override protected WidgetListStringListEdit createListWidget(int x, int y) {
        current = new GroupList();
        return current;
    }

    @Override public void initGui() {
        if (current != null) scroll = current.getScrollbar().getValue();
        if (restoreListScroll) { scroll = listScroll; restoreListScroll = false; }
        clearOptions();
        rebuild = false;
        super.initGui();
        current.restorePosition();
        int right = dialogLeft + dialogWidth - 6;
        if (presets) {
            action(right - 60, 60, tr("back"), tr("back"), () -> showPresets(false));
        } else if (moving != null) {
            action(right - 60, 60, tr("back"), tr("back"), () -> finishMove(null));
        } else {
            if (offersPresets()) action(right-178,53,tr("presets"),tr("presets"),() -> showPresets(true));
            action(right - 123, 79, "§a+ §f" + tr("create"), tr("create"), this::createGroup);
            action(right - 42, 20, "§a✓", tr("save"), this::save);
            action(right - 20, 20, "§c×", tr("cancel"), this::onClose);
        }
    }

    private void action(int x, int width, String label, String hint, Runnable click) {
        var button = new ButtonGeneric(x, dialogTop + 2, width, 16, label);
        button.setHoverStrings(hint);
        addButton(button, (IButtonActionListener) (b, mouse) -> { setActiveKeybindButton(null); click.run(); });
    }

    private int listScroll;
    private boolean restoreListScroll;

    private void showPresets(boolean show) {
        if (show) listScroll = current.getScrollbar().getValue();
        presets = show;
        restoreListScroll = !show;
        current.getScrollbar().setValue(0);
        refresh(null);
    }

    private void importPreset(BlockRenderPresets.Preset preset) {
        String name = tr("preset." + preset.key());
        if (draft.groups.stream().anyMatch(g -> preset.key().equals(g.preset) || name.equals(g.name.strip()))) {
            error = tr("exists", name);
            return;
        }
        Group group = new Group(name);
        group.preset = preset.key();
        group.includesLiquidDefaults = true;
        for (String id : preset.ids()) group.rows.add(new Row(id, true));
        draft.groups.add(0, group);
        presets = false;
        refresh(group);
    }

    private void createGroup() {
        Set<String> names = new HashSet<>();
        for (Group group : draft.groups) names.add(group.name);
        int n = 1;
        String prefix = tr("create") + " ";
        while (names.contains(prefix + n)) n++;
        focusName = new Group(prefix + n);
        draft.groups.add(0, focusName);
        refresh(focusName);
    }

    private void refresh(Object target) {
        reveal = target;
        rebuild = true;
        error = "";
    }

    private void requestDissolve(Group group) {
        if (group.rows.isEmpty()) {
            dissolve(group);
            return;
        }
        GuiBase.openGui(new ConfirmScreen(confirmed -> {
            if (confirmed) dissolve(group);
            GuiBase.openGui(this);
        }, Component.translatable("halfmasa.picker.group.confirm", group.name),
                Component.translatable("halfmasa.picker.group.consequences", group.rows.size()),
                Component.translatable("halfmasa.picker.group.action"), CommonComponents.GUI_CANCEL));
    }

    private void dissolve(Group group) {
        draft.loose.rows.addAll(group.rows);
        draft.loose.open = true;
        draft.groups.remove(group);
        bindings.remove(group);
        refresh(draft.loose);
    }

    private void finishMove(Group target) {
        var source = moving;
        moving = null;
        if (target != null && target != source.group) {
            source.group.rows.remove(source.row);
            target.rows.add(source.row);
            target.open = true;
        }
        refresh(source.row);
    }

    private boolean show(Row row) {
        return row.on || Configs.REGISTRY_PICKER_ENTRY_TOGGLE.getBooleanValue();
    }

    /** Use MaLiLib's own viewport, scrollbar, input dispatch and row geometry. */
    private final class GroupList extends WidgetListStringListEdit {
        GroupList() {
            super(dialogLeft + 10, dialogTop + 20, getBrowserWidth(), getBrowserHeight(),
                    dialogWidth - 100, PickerGroupScreen.this);
        }

        @Override protected Collection<String> getAllEntries() {
            lines.clear();
            rowGroups.clear();
            if (presets) return BlockRenderPresets.ALL.stream().map(BlockRenderPresets.Preset::key).toList();
            List<String> ids = new ArrayList<>();
            List<String> entries = new ArrayList<>();
            for (var group : draft.groups) {
                if (draft.groups.size() > 1) {
                    lines.add(new Line(group, null, -1));
                    entries.add(group.name);
                }
                if (moving != null || !group.open && draft.groups.size() > 1) continue;
                for (var row : group.rows) {
                    if (!show(row)) continue;
                    lines.add(new Line(group, row, ids.size()));
                    rowGroups.add(group);
                    ids.add(row.value);
                    entries.add(row.value);
                }
            }
            // The native item widget uses this size to decide which arrows fit.
            config.setStrings(ids);
            return entries;
        }

        void restorePosition() {
            int count = Math.max(1, maxVisibleBrowserEntries);
            for (int i = 0; reveal != null && i < lines.size(); i++) {
                var item = lines.get(i);
                if (item.row == reveal || item.row == null && item.group == reveal) {
                    if (i < scroll || i >= scroll + count) scroll = Math.max(0, i - count + 1);
                    break;
                }
            }
            reveal = null;
            scrollBar.setValue(Math.clamp(scroll, 0, Math.max(0, listContents.size()-count)));
            if (lastScrollbarPosition != scrollBar.getValue()) {
                lastScrollbarPosition = scrollBar.getValue();
                reCreateListEntryWidgets();
            }
            focusName = null;
        }

        @Override protected WidgetStringListEditEntry createListEntryWidget(int x, int y, int index,
                boolean odd, String value) {
            if (presets) return new PresetEntry(x,y,browserEntryWidth,browserEntryHeight,odd,this,
                    BlockRenderPresets.ALL.get(index));
            Line line = index < 0 ? new Line(draft.loose, null, -1) : lines.get(index);
            if (index >= 0 && line.row == null)
                return new Header(x,y,browserEntryWidth,browserEntryHeight,odd,this,line.group);
            return new Entry(x,y,browserEntryWidth,browserEntryHeight,odd,this,line);
        }

        // Text responders own the drafts. Only Save/Escape may publish the complete grouped list.
        @Override public void applyPendingModifications() {}
        @Override public boolean wereConfigsModified() { return false; }
    }

    //#if MC >= 1.21.11
    private final class PresetEntry extends WidgetStringListEditEntry {
    //#else
    //$$ private final class PresetEntry extends WidgetStringListEditEntry implements PickerAction.Handler {
    //#endif
        PresetEntry(int x,int y,int w,int h,boolean odd,GroupList list,BlockRenderPresets.Preset preset) {
            super(x,y,w,h,-1,odd,"","",list);
            addLabel(x+6,y+6,w-80,12,0xFFFFFFFF,tr("preset."+preset.key())+"  ("+preset.ids().size()+")");
            var button = new ButtonGeneric(x+w-66,y+1,64,20,"§a+ §f"+tr("import"));
            addButton(button,(IButtonActionListener) (b,m) -> importPreset(preset));
        }
        //#if MC >= 1.21.11
        @Override protected void addListActionButton(int x,int y,ButtonType type) {}
        //#endif
    }

    //#if MC >= 1.21.11
    private final class Header extends WidgetStringListEditEntry {
    //#else
    //$$ private final class Header extends WidgetStringListEditEntry implements PickerAction.Handler {
    //#endif
        Header(int x, int y, int w, int h, boolean odd, GroupList list, Group group) {
            super(x,y,w,h,-1,odd,"","",list);
            if (moving != null) {
                control(x+2,w-4,label(group)+"  ("+group.rows.size()+")",tr("move"),() -> finishMove(group));
                return;
            }
            control(x+2,18,group.open ? "−" : ">",tr("fold"),() -> {
                group.open = !group.open;
                refresh(group);
            });
            control(x+w-20,18,"§a+",tr("add"),() -> {
                var row = new Row("",true);
                group.open = true;
                group.rows.add(row);
                refresh(row);
            });
            addLabel(x+w-183,y+6,30,12,0xFFCCCCCC,Integer.toString(group.rows.size()));
            if (group == draft.loose) {
                addLabel(x+25,y+6,w-215,12,0xFFFFFFFF,label(group));
                return;
            }
            GuiTextFieldGeneric field = createTextField(x+21,y+2,w-212,17);
            //#if MC >= 1.21.11
            addTextField(field,null,fi.dy.masa.malilib.gui.wrappers.TextFieldType.STRING);
            //#else
            //$$ addTextField(field,null);
            //#endif
            field.setMaxLengthWrapper(Math.max(256,group.name.length()));
            //#if MC >= 1.21.11
            field.setValueWrapper(group.name);
            //#else
            //$$ field.setTextWrapper(group.name);
            //#endif
            field.setResponder(value -> group.name=value);
            if (group == focusName) {
                field.setFocused(true);
                field.setCursorPosition(group.name.length());
                field.setHighlightPos(0);
            }
            var key = new ConfigButtonKeybind(x+w-154,y+1,82,20,binding(group).getKeybind(),PickerGroupScreen.this);
            addButton(key,dirty);
            control(x+w-69,21,"§c×",tr("dissolve"),() -> requestDissolve(group));
            var toggle = new ButtonGeneric(x+w-44,y+2,23,18,"");
            RegistryListEntry.updateToggle(toggle,group.on);
            toggle.setHoverStrings(tr("toggle"));
            addButton(toggle,(IButtonActionListener) (b,m) -> {group.on=!group.on;refresh(null);});
        }

        private void control(int left, int width, String text, String hint, Runnable click) {
            var button = new ButtonGeneric(left,y+2,width,18,text);
            button.setHoverStrings(hint);
            addButton(button,(IButtonActionListener) (b,m) -> click.run());
        }

        //#if MC >= 1.21.11
        @Override protected void addListActionButton(int x,int y,ButtonType type) {
            // A header is not the native empty-list placeholder.
        }
        //#endif
    }

    private final class Entry extends RegistryListEntry {
        private final Line line;

        Entry(int x, int y, int w, int h, boolean odd, GroupList list, Line line) {
            super(x,y,w,h,line.index,odd,line.row == null ? "" : line.row.value,
                    defaultValueFor(line.index),list,PickerGroupScreen.this,PickerGroupScreen.this.kinds);
            this.line = line;
            if (line.row == null) return;
            //#if MC >= 1.21.11
            textField.textField().setResponder(value -> line.row.value=value);
            //#else
            //$$ textField.getTextField().setResponder(value -> line.row.value=value);
            //#endif
            if (Configs.REGISTRY_PICKER_ENTRY_TOGGLE.getBooleanValue()) {
                var toggle = new ButtonGeneric(x+w-44,y+2,23,18,"");
                updateToggle(toggle,line.row.on);
                addButton(toggle,(IButtonActionListener) (b,m) -> {
                    line.row.on = !line.row.on;
                    updateToggle(toggle,line.row.on);
                });
            }
            if (draft.groups.size() > 1) {
                var move = new ButtonGeneric(x+w-57,y+2,12,18,"→");
                move.setHoverStrings(tr("move"));
                addButton(move,(IButtonActionListener) (b,m) -> {moving=line;refresh(line.group);});
            }
        }

        @Override public void applyNewValueToConfig() {
            if (line.row != null) line.row.value = draftValue();
        }

        //#if MC >= 1.21.11
        @Override protected void addListActionButton(int x,int y,ButtonType type) {
            // Called from the native constructor before this.line is assigned.
        //#else
        //$$ @Override public boolean handlesPickerActions() { return true; }
        //$$ @Override public void pickerAction(int x, int y, PickerAction type) {
        //#endif
            //#if MC >= 1.21.11
            if (draft.groups.size() > 1 && (type == ButtonType.MOVE_UP || type == ButtonType.MOVE_DOWN)) {
            //#else
            //$$ if (draft.groups.size() > 1 && (type == PickerAction.MOVE_UP || type == PickerAction.MOVE_DOWN)) {
            //#endif
                //#if MC >= 1.21.11
                int other = listIndex + (type == ButtonType.MOVE_UP ? -1 : 1);
                //#else
                //$$ int other = listIndex + (type == PickerAction.MOVE_UP ? -1 : 1);
                //#endif
                if (rowGroups.get(listIndex) != rowGroups.get(other)) return;
                //#if MC >= 1.21.11
                x -= type == ButtonType.MOVE_UP ? 5 : 2;
                //#else
                //$$ x -= type == PickerAction.MOVE_UP ? 5 : 2;
                //#endif
            }
            var action = new ButtonGeneric(x,y,type.getIcon(),type.getDisplayName());
            addButton(action,(IButtonActionListener) (b,m) -> {
                var rows = line.group.rows;
                switch (type) {
                    case ADD -> {
                        var row = new Row("",true);
                        rows.add(line.row == null ? 0 : rows.indexOf(line.row),row);
                        refresh(row);
                    }
                    case REMOVE -> {rows.remove(line.row);refresh(null);}
                    case MOVE_UP -> swap(line,-1);
                    case MOVE_DOWN -> swap(line,1);
                }
            });
        }

        @Override protected void open() {
            RegistryPickerScreen.openSingle(PickerGroupScreen.this,PickerGroupScreen.this.kinds,entry -> {
                if (line.row == null) line.group.rows.add(new Row(entry.id(),true));
                else line.row.value = entry.id();
            });
        }

        //#if MC >= 26.4
        //$$ @Override public void render(GuiContext ctx,boolean selected) {
        //$$     super.render(ctx,selected);
        //#else
        //#if MC >= 1.21.11
        @Override public void render(GuiContext ctx,int mx,int my,boolean selected) {
        //#else
        //#if MC >= 1.21.8
        //$$ @Override public void render(GuiGraphics ctx,int mx,int my,boolean selected) {
        //#else
        //$$ @Override public void render(int mx,int my,boolean selected,GuiGraphics ctx) {
        //#endif
        //#endif
            //#if MC >= 1.21.8
            super.render(ctx,mx,my,selected);
            //#else
            //$$ super.render(mx,my,selected,ctx);
            //#endif
        //#endif
            if (line.row != null && (!line.group.on || !line.row.on))
                //#if MC >= 1.21.8
                RenderUtils.drawRect(ctx,x+20,y+2,width-180,18,0x78000000);
                //#else
                //$$ ctx.fill(x+20,y+2,x+width-160,y+20,0x78000000);
                //#endif
        }
    }

    private String defaultValueFor(int index) {
        var defaults = draft.owner.getDefaultStrings();
        return index >= 0 && index < defaults.size() ? defaults.get(index) : "";
    }

    private void swap(Line line, int step) {
        var rows = line.group.rows;
        int index = rows.indexOf(line.row);
        int next = index + step;
        while (next >= 0 && next < rows.size()) {
            if (show(rows.get(next))) {
                Collections.swap(rows,index,next);
                refresh(line.row);
                break;
            }
            next += step;
        }
    }

    private void save() {
        Set<String> names = new HashSet<>();
        for (var g : draft.groups) {
            if (g == draft.loose) continue;
            g.name = g.name.strip();
            if (g.name.isEmpty() || !names.add(g.name)) {error=tr("duplicate");return;}
            //#if MC >= 1.21.11
            g.key = binding(g).getHotkeyStringValue();
            //#else
            //$$ g.key = binding(g).getStringValue();
            //#endif
        }
        if (!draft.save()) {error=tr("failed");return;}
        if (!draft.mod.equals("halfmasa")) PickerGroupHotkeys.reload();
        onClose();
    }

    //#if MC >= 26.4
    //$$ @Override public void extractRenderState(GuiGraphicsExtractor ctx) {
    //$$     if (rebuild) initGui();
    //$$     super.extractRenderState(ctx);
    //$$ }
    //$$ @Override protected void drawTitle(GuiContext ctx) {
    //#else
    //#if MC >= 26.1
    @Override public void extractRenderState(GuiGraphicsExtractor ctx,int mx,int my,float tick) {
    //#else
    //$$ @Override public void render(GuiGraphics ctx,int mx,int my,float tick) {
    //#endif
        if (rebuild) initGui();
        //#if MC >= 26.1
        super.extractRenderState(ctx,mx,my,tick);
        //#else
        //$$ super.render(ctx,mx,my,tick);
        //#endif
    }

    //#if MC >= 1.21.11
    @Override protected void drawTitle(GuiContext ctx,int mouseX,int mouseY,float tick) {
    //#else
    //$$ @Override protected void drawTitle(GuiGraphics ctx,int mouseX,int mouseY,float tick) {
    //#endif
    //#endif
        String text = !error.isEmpty() ? error : presets ? tr(draft.owner == Configs.BLOCK_RENDER_WHITELIST
                ? "keep" : "hide") : moving == null ? title : tr("move");
        int available = dialogWidth - (presets || moving != null ? 80 : offersPresets() ? 196 : 141);
        drawStringWithShadow(ctx,font.plainSubstrByWidth(text,available),dialogLeft+10,
                dialogTop+6,error.isEmpty() ? COLOR_WHITE : 0xFFFF8888);
    }

    @Override public void onClose() {
        if (presets) showPresets(false);
        else if (moving != null) finishMove(null);
        else GuiBase.openGui(getParent());
    }
    @Override public String getModId() { return draft.mod; }
    @Override public List<ConfigOptionWrapper> getConfigs() { return List.of(); }
    @Override public IConfigInfoProvider getHoverInfoProvider() { return null; }
    @Override public ButtonPressDirtyListenerSimple getButtonPressListener() { return dirty; }
    @Override public void addKeybindChangeListener(Runnable listener) { listeners.add(listener); }
    @Override public void clearOptions() { setActiveKeybindButton(null); listeners.clear(); }
    @Override public void setActiveKeybindButton(ConfigButtonKeybind button) {
        if (recording != null) recording.onClearSelection();
        recording = button;
        if (button != null) button.onSelected();
        listeners.forEach(Runnable::run);
    }
    //#if MC >= 1.21.10
    @Override public boolean onKeyTyped(KeyEvent event) {
    //#else
    //$$ @Override public boolean onKeyTyped(int key, int scanCode, int modifiers) {
    //#endif
        //#if MC >= 1.21.10
        if (recording != null) {recording.onKeyPressed(event.key()); return true;}
        //#else
        //$$ if (recording != null) {recording.onKeyPressed(key); return true;}
        //#endif
        //#if MC >= 1.21.10
        //#if MC >= 26.3
        if (event.key()==ScanCodes.SCAN_ESCAPE) {
        //#else
        //$$ if (event.key()==GLFW.GLFW_KEY_ESCAPE) {
        //#endif
        //#else
        //$$ if (key==GLFW.GLFW_KEY_ESCAPE) {
        //#endif
            if (presets) showPresets(false);
            else if (moving != null) finishMove(null);
            else save();
            return true;
        }
        //#if MC >= 1.21.10
        return super.onKeyTyped(event);
        //#else
        //$$ return super.onKeyTyped(key,scanCode,modifiers);
        //#endif
    }
    //#if MC >= 1.21.10
    @Override public boolean onCharTyped(CharacterEvent event) {
    //#else
    //$$ @Override public boolean onCharTyped(char c,int modifiers) {
    //#endif
        //#if MC >= 1.21.10
        return recording != null || super.onCharTyped(event);
        //#else
        //$$ return recording != null || super.onCharTyped(c,modifiers);
        //#endif
    }
    //#if MC >= 1.21.10
    @Override public boolean onMouseClicked(MouseButtonEvent event,boolean twice) {
    //#else
    //$$ @Override public boolean onMouseClicked(int mx,int my,int button) {
    //#endif
        var before = recording;
        //#if MC >= 1.21.10
        boolean handled = super.onMouseClicked(event,twice);
        //#else
        //$$ boolean handled = super.onMouseClicked(mx,my,button);
        //#endif
        //#if MC >= 1.21.10
        if (before != null && before == recording && !before.isMouseOver((int)event.x(),(int)event.y()))
        //#else
        //$$ if (before != null && before == recording && !before.isMouseOver(mx,my))
        //#endif
            setActiveKeybindButton(null);
        return handled;
    }
}
