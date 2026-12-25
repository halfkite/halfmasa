//#if MC < 1.21.11
//$$ package io.github.halfmasa.xaerobinding.picker;

//$$ import fi.dy.masa.malilib.gui.MaLiLibIcons;
//$$ import fi.dy.masa.malilib.util.StringUtils;
//$$ import java.util.Locale;

//$$ /** MaLiLib keeps WidgetStringListEditEntry.ButtonType private on older releases. */
//$$ public enum PickerAction {
//$$     ADD(MaLiLibIcons.PLUS), REMOVE(MaLiLibIcons.MINUS),
//$$     MOVE_UP(MaLiLibIcons.ARROW_UP), MOVE_DOWN(MaLiLibIcons.ARROW_DOWN);

//$$     private final MaLiLibIcons icon;
//$$     PickerAction(MaLiLibIcons icon) { this.icon = icon; }
//$$     public MaLiLibIcons getIcon() { return icon; }
//$$     public String getDisplayName() {
//$$         return StringUtils.translate("malilib.gui.button.hovertext." + name().toLowerCase(Locale.ROOT));
//$$     }

//$$     public interface Handler {
//$$         default boolean handlesPickerActions() { return true; }
//$$         default void pickerAction(int x, int y, PickerAction action) {}
//$$     }
//$$ }
//#endif
