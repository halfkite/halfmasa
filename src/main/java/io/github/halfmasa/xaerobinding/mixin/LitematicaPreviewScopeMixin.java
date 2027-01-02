package io.github.halfmasa.xaerobinding.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//#if MC >= 1.21.11
import fi.dy.masa.malilib.render.GuiContext;
//#else
//$$ import net.minecraft.client.Minecraft;
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
import io.github.halfmasa.xaerobinding.feature.minihud.LitematicaPreviewFrame;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "fi.dy.masa.litematica.render.OverlayRenderer", remap = false)
public abstract class LitematicaPreviewScopeMixin
{
    //#if MC <= 1.21.4
    //$$ // Older Litematica releases on the same Minecraft version omit the profiler.
    //$$ // The external target is not remapped. Specify both development and Fabric runtime descriptors.
    //$$ private static final String NAMED = "renderHoverInfo(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/GuiGraphics;";
    //$$ private static final String INTERMEDIARY = "renderHoverInfo(Lnet/minecraft/class_310;Lnet/minecraft/class_332;";

    //$$ @org.spongepowered.asm.mixin.injection.Group(name = "halfmasaHover", min = 1, max = 1)
    //$$ @WrapMethod(method = { NAMED + ")V", INTERMEDIARY + ")V" }, require = 0)
    //$$ private void halfmasa$hoverPreviewLegacy(Minecraft client, GuiGraphics ctx, Operation<Void> original)
    //$$ {
    //$$     LitematicaPreviewFrame.render(() -> original.call(client, ctx));
    //$$ }

    //$$ @org.spongepowered.asm.mixin.injection.Group(name = "halfmasaHover", min = 1, max = 1)
    //$$ @WrapMethod(method = { NAMED + "Lnet/minecraft/util/profiling/ProfilerFiller;)V",
    //$$                        INTERMEDIARY + "Lnet/minecraft/class_3695;)V" }, require = 0)
    //#else
    @WrapMethod(method = "renderHoverInfo")
    //#endif
    //#if MC >= 1.21.11
    private void halfmasa$hoverPreview(GuiContext ctx, ProfilerFiller profiler, Operation<Void> original)
    {
        LitematicaPreviewFrame.render(() -> original.call(ctx, profiler));
    }
    //#else
    //#if MC > 1.21.5
    //$$ private void halfmasa$hoverPreview(GuiGraphics ctx, Minecraft client, ProfilerFiller profiler, Operation<Void> original)
    //$$ {
    //$$     LitematicaPreviewFrame.render(() -> original.call(ctx, client, profiler));
    //$$ }
    //#else
    //$$ private void halfmasa$hoverPreview(Minecraft client, GuiGraphics ctx, ProfilerFiller profiler, Operation<Void> original)
    //$$ {
    //$$     LitematicaPreviewFrame.render(() -> original.call(client, ctx, profiler));
    //$$ }
    //#endif
    //#endif
}
