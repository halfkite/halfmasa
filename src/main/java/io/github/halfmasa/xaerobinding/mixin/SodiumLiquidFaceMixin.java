package io.github.halfmasa.xaerobinding.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.halfmasa.xaerobinding.feature.renderfilter.RenderFilterController;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer", remap = false)
public abstract class SodiumLiquidFaceMixin {
    @ModifyExpressionValue(method = "isFullBlockFluidSideVisible", at = @At(value = "INVOKE",
            //#if MC >= 26.1
            target = "Lnet/minecraft/world/level/BlockGetter;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
            //#else
            //$$ target = "Lnet/minecraft/class_1922;method_8320(Lnet/minecraft/class_2338;)Lnet/minecraft/class_2680;"), require=0)
            //#endif
    private BlockState halfmasa$neighbor(BlockState state) {
        // Keep adjacent fluids connected, including water inside hidden blocks.
        return RenderFilterController.INSTANCE.hideBlock(state) ? state.getFluidState().createLegacyBlock() : state;
    }

    @ModifyExpressionValue(method = "isFluidSideExposed", at = @At(value = "INVOKE",
            //#if MC >= 26.1
            target = "Lnet/minecraft/client/renderer/block/BlockAndTintGetter;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
            //#else
            //$$ target = "Lnet/minecraft/class_1920;method_8320(Lnet/minecraft/class_2338;)Lnet/minecraft/class_2680;"), require=0)
            //#endif
    private BlockState halfmasa$side(BlockState state) {
        return halfmasa$neighbor(state);
    }
}
