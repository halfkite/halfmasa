package io.github.halfmasa.xaerobinding.mixin;

import io.github.halfmasa.xaerobinding.feature.renderfilter.FilteredLighting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class FilteredLightChunkMixin {
    //#if MC >= 1.21.5
    @Inject(method="setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Lnet/minecraft/world/level/block/state/BlockState;",at=@At("RETURN"))
    //#else
    //$$ @Inject(method="setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",at=@At("RETURN"))
    //#endif
    //#if MC >= 1.21.5
    private void halfmasa$changed(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> result) {
    //#else
    //$$ private void halfmasa$changed(BlockPos pos, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> result) {
    //#endif
        if (result.getReturnValue()!=null && result.getReturnValue()!=state)
            FilteredLighting.changed((LevelChunk)(Object)this,pos);
    }
}
