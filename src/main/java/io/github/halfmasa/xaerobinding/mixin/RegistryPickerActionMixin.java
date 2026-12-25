//#if MC < 1.21.11
//$$ package io.github.halfmasa.xaerobinding.mixin;

//$$ import fi.dy.masa.malilib.gui.widgets.WidgetStringListEditEntry;
//$$ import io.github.halfmasa.xaerobinding.picker.PickerAction;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.injection.*;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//$$ @Mixin(value=WidgetStringListEditEntry.class, remap=false)
//$$ public abstract class RegistryPickerActionMixin {
//$$     @Inject(method="addListActionButton", at=@At("HEAD"), cancellable=true)
//$$     private void halfmasa$pickerAction(int x, int y, @Coerce Object type, CallbackInfo ci) {
//$$         if ((Object)this instanceof PickerAction.Handler row && row.handlesPickerActions()) {
//$$             row.pickerAction(x, y, PickerAction.valueOf(((Enum<?>)type).name()));
//$$             ci.cancel();
//$$         }
//$$     }
//$$ }
//#endif
