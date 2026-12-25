//#if MC >= 1.21.1
package io.github.halfmasa.xaerobinding.picker;

import fi.dy.masa.malilib.gui.button.IButtonActionListener;
import java.util.Set;
import fi.dy.masa.malilib.gui.GuiStringListEdit;
import fi.dy.masa.malilib.gui.widgets.WidgetListStringListEdit;
import fi.dy.masa.malilib.gui.widgets.WidgetStringListEditEntry;
//#if MC >= 1.21.11
import fi.dy.masa.malilib.render.GuiContext;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
//#if MC >= 1.21.10
import net.minecraft.client.input.MouseButtonEvent;
//#endif
import com.mojang.blaze3d.platform.InputConstants;

//#if MC >= 1.21.11
public class RegistryListEntry extends WidgetStringListEditEntry {
//#else
//$$ public class RegistryListEntry extends WidgetStringListEditEntry implements PickerAction.Handler {
//#endif
    private final Set<RegistryIndex.Kind> kinds;
    private final GuiStringListEdit screen;
    private String lastValue;
    private RegistryIndex.Entry lastIcon;
    public RegistryListEntry(int x,int y,int width,int height,int index,boolean odd,String initial,String def,WidgetListStringListEdit parent,GuiStringListEdit screen,Set<RegistryIndex.Kind> kinds){
        super(x,y,width,height,index,odd,initial,def,parent);
        this.screen=screen;this.kinds=kinds;
        if (textField != null && kinds.contains(RegistryIndex.Kind.ENTITY))
            //#if MC >= 1.21.11
            textField.textField().setMaxLengthWrapper(Math.max(2048, initial.length()));
            //#else
            //$$ textField.getTextField().setMaxLengthWrapper(Math.max(2048, initial.length()));
            //#endif
        if (!isDummy() && parent.getConfig() instanceof PickerEditList entries) {
            var toggle = new fi.dy.masa.malilib.gui.button.ButtonGeneric(x + width - 44, y + 2, 23, 18, "");
            updateToggle(toggle, entries.enabled(index));
            addButton(toggle, (IButtonActionListener) (button, mouse) -> {
                entries.toggle(index);
                updateToggle(toggle, entries.enabled(index));
                parent.markConfigsModified();
            });
        }
        addButton(new RegistryPickerButton(x + width - 18, y + 1, 16, 20),
                (IButtonActionListener) (button, mouse) -> open());
    }
    static void updateToggle(fi.dy.masa.malilib.gui.button.ButtonGeneric button, boolean enabled) {
        button.setDisplayString((enabled ? "§a" : "§c") + net.minecraft.network.chat.Component.translatable(
                enabled ? "halfmasa.picker.on" : "halfmasa.picker.off").getString());
        button.setHoverStrings(net.minecraft.network.chat.Component.translatable(
                enabled ? "halfmasa.picker.disable" : "halfmasa.picker.enable").getString());
    }

    //#if MC >= 1.21.11
    @Override protected void addListActionButton(int x, int y, ButtonType type) {
        if (!(parent.getConfig() instanceof PickerEditList entries)) {
            super.addListActionButton(x, y, type);
            return;
        }
    //#else
    //$$ @Override public boolean handlesPickerActions() { return parent.getConfig() instanceof PickerEditList; }
    //$$ @Override public void pickerAction(int x, int y, PickerAction type) {
    //$$     var entries = (PickerEditList) parent.getConfig();
    //#endif
        var action = new fi.dy.masa.malilib.gui.button.ButtonGeneric(x, y, type.getIcon(), type.getDisplayName());
        addButton(action, (IButtonActionListener) (button, mouse) -> {
            PickerScrollMemory.applyHidden(screen, entries);
            parent.applyPendingModifications();
            switch (type) {
                case ADD -> entries.insert(isDummy() ? 0 : listIndex);
                case REMOVE -> entries.remove(listIndex);
                case MOVE_UP -> entries.move(listIndex, listIndex - 1);
                case MOVE_DOWN -> entries.move(listIndex, listIndex + 1);
            }
            parent.markConfigsModified();
            parent.refreshEntries();
        });
    }
    @Override protected int addTextField(int x,int y,int resetX,int width,int height,String value){
        return super.addTextField(x+20,y,resetX-18,width-38,height,value);
    }
    //#if MC >= 1.21.11
    //#if MC >= 26.4
    //$$ @Override public void render(GuiContext ctx, boolean selected){
    //#else
    @Override public void render(GuiContext ctx,int mx,int my,boolean selected){
    //#endif
    //#elseif MC >= 1.21.8
    //$$ @Override public void render(GuiGraphics ctx,int mx,int my,boolean selected){
    //#else
    //$$ @Override public void render(int mx, int my, boolean selected, GuiGraphics ctx) {
    //#endif
        //#if MC >= 26.4
        //$$ int mx = ctx.mouseX();
        //$$ int my = ctx.mouseY();
        //#endif
        //#if MC >= 1.21.8
        //#if MC >= 26.4
        //$$ super.render(ctx, selected);
        //#else
        super.render(ctx,mx,my,selected);
        //#endif
        //#else
        //$$ super.render(mx, my, selected, ctx);
        //#endif
        if(isDummy()||textField==null)return;
        //#if MC >= 1.21.11
        String value=textField.textField().getValue();
        //#else
        //$$ String value=textField.getTextField().getValue();
        //#endif
        if(!value.equals(lastValue)){lastValue=value;lastIcon=RegistryIndex.first(value,kinds);}
        if(lastIcon!=null)ctx.renderItem(lastIcon.icon(),x+22,y+3);
        if (parent.getConfig() instanceof PickerEditList entries && !entries.enabled(listIndex))
            //#if MC >= 1.21.8
            fi.dy.masa.malilib.render.RenderUtils.drawRect(ctx, x + 20, y + 2, width - 180, 18, 0x78000000);
            //#else
            //$$ ctx.fill(x+20,y+2,x+width-160,y+20,0x78000000);
            //#endif
    }
    //#if MC >= 1.21.10
    @Override protected boolean onMouseClickedImpl(MouseButtonEvent click, boolean doubleClick)
    {
        return clickIcon(click.x(), click.y(), click.button()) || super.onMouseClickedImpl(click, doubleClick);
    }
    //#else
    //$$ @Override protected boolean onMouseClickedImpl(int mouseX, int mouseY, int button) {
    //$$     return clickIcon(mouseX, mouseY, button) || super.onMouseClickedImpl(mouseX, mouseY, button);
    //$$ }
    //#endif

    private boolean clickIcon(double mouseX, double mouseY, int button)
    {
        if (button == InputConstants.MOUSE_BUTTON_LEFT && this.lastIcon != null
                && mouseX >= x + 22 && mouseX < x + 38 && mouseY >= y + 3 && mouseY < y + 19)
        {
            open();
            return true;
        }
        return false;
    }

    int index() { return listIndex; }
    //#if MC >= 1.21.11
    String draftValue() { return textField.textField().getValue(); }
    //#else
    //$$ String draftValue() { return textField.getTextField().getValue(); }
    //#endif
    //#if MC >= 1.21.11
    void restoreValue(String value) { textField.textField().setValue(value); }
    //#else
    //$$ void restoreValue(String value) { textField.getTextField().setValue(value); }
    //#endif

    protected void open()
    {
        var draft = PickerScrollMemory.remember(screen, parent);
        RegistryPickerScreen.openSingle(screen, kinds, entry -> {
            if (isDummy()) PickerScrollMemory.addFirstEntry(screen, parent.getConfig(), entry.id());
            else draft.put(listIndex, entry.id());
        });
    }
}
//#endif
