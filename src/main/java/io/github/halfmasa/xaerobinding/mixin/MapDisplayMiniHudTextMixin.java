package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.1
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//#if MC >= 1.21.11
import fi.dy.masa.malilib.render.GuiContext;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
import fi.dy.masa.malilib.render.RenderUtils;
import io.github.halfmasa.xaerobinding.feature.treasuremap.TreasureMapFeature;
import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RenderUtils.class, remap = false)
public abstract class MapDisplayMiniHudTextMixin
{
    //#if MC >= 26.1.2
    @WrapOperation(method = "renderText(Lfi/dy/masa/malilib/render/GuiContext;IIDIILfi/dy/masa/malilib/config/HudAlignment;ZZZLjava/util/List;)I",
            at = @At(value = "INVOKE", target = "Lfi/dy/masa/malilib/render/GuiContext;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)V"),
            require = 0)
    private static void halfmasa$recordMiniHudText(GuiContext context, Font font, String text,
                                                  int x, int y, int color, boolean shadow, Operation<Void> original)
    //#elseif MC >= 1.21.11
    //$$ @WrapOperation(method = "renderText(Lfi/dy/masa/malilib/render/GuiContext;IIDIILfi/dy/masa/malilib/config/HudAlignment;ZZZLjava/util/List;)I",
    //$$         at = @At(value = "INVOKE", target = "Lfi/dy/masa/malilib/render/GuiContext;method_51433(Lnet/minecraft/class_327;Ljava/lang/String;IIIZ)V"), require = 0)
    //$$ private static void halfmasa$recordMiniHudText(GuiContext context, Font font, String text,
    //$$                                               int x, int y, int color, boolean shadow, Operation<Void> original)
    //#elseif MC >= 1.21.8
    //$$ @WrapOperation(method = "renderText(Lnet/minecraft/class_332;IIDIILfi/dy/masa/malilib/config/HudAlignment;ZZZLjava/util/List;)I",
    //$$         at = @At(value = "INVOKE", target = "Lnet/minecraft/class_332;method_51433(Lnet/minecraft/class_327;Ljava/lang/String;IIIZ)V"), require = 0)
    //$$ private static void halfmasa$recordMiniHudText(GuiGraphics context, Font font, String text,
    //$$                                               int x, int y, int color, boolean shadow, Operation<Void> original)
    //#else
    //$$ @WrapOperation(method = "renderText(IIDIILfi/dy/masa/malilib/config/HudAlignment;ZZZLjava/util/List;Lnet/minecraft/class_332;)I",
    //$$         at = @At(value = "INVOKE", target = "Lnet/minecraft/class_332;method_51433(Lnet/minecraft/class_327;Ljava/lang/String;IIIZ)I"), require = 0)
    //$$ private static int halfmasa$recordMiniHudText(GuiGraphics context, Font font, String text,
    //$$                                              int x, int y, int color, boolean shadow, Operation<Integer> original)
    //#endif
    {
        //#if MC >= 1.21.8
        original.call(context, font, text, x, y, color, shadow);
        //#else
        //$$ int result = original.call(context, font, text, x, y, color, shadow);
        //#endif
        TreasureMapFeature.recordMiniHudLine(context, text, x, y);
        //#if MC < 1.21.8
        //$$ return result;
        //#endif
    }
}
//#endif
