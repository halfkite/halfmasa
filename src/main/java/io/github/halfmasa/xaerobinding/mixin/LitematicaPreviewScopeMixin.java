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
    @WrapMethod(method = "renderHoverInfo")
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
