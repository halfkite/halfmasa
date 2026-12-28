package io.github.halfmasa.xaerobinding.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//#if MC >= 1.21.11
import fi.dy.masa.malilib.render.InventoryOverlayContext;
//#else
//$$ import fi.dy.masa.malilib.render.InventoryOverlay.Context;
//#endif
import io.github.halfmasa.xaerobinding.feature.minihud.LitematicaPreviewFrame;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "fi.dy.masa.litematica.util.InventoryUtils", remap = false)
public abstract class LitematicaPreviewInventoryMixin
{
    @WrapMethod(method = "getTargetInventory")
//#if MC >= 1.21.11
    private static InventoryOverlayContext halfmasa$previewTarget(Level level, BlockPos pos, Operation<InventoryOverlayContext> original)
//#else
//$$     private static Context halfmasa$previewTarget(Level level, BlockPos pos, Operation<Context> original)
//#endif
    {
        return LitematicaPreviewFrame.lookup(level, pos, () -> original.call(level, pos));
    }
}
