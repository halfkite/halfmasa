package io.github.halfmasa.xaerobinding.mixin;

import io.github.halfmasa.xaerobinding.feature.renderfilter.FilteredLighting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//#if MC >= 26.1
import net.minecraft.client.renderer.block.BlockAndTintGetter;
//#else
//$$ import net.minecraft.world.level.BlockAndTintGetter;
//#endif
//#if MC >= 1.21.5
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
//#else
//$$ import net.minecraft.client.renderer.chunk.RenderChunkRegion;
//#endif
//#if MC >= 26.1
import net.minecraft.client.renderer.block.BlockModelLighter;
//#else
//$$ import net.minecraft.client.renderer.block.ModelBlockRenderer;
//#endif
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

//#if MC >= 26.1
@Mixin(BlockModelLighter.class)
//#else
//#if MC >= 1.21.5
//$$ @Mixin(targets="net.minecraft.client.renderer.block.ModelBlockRenderer$AmbientOcclusionRenderStorage")
//#else
//$$ @Mixin(targets="net.minecraft.client.renderer.block.ModelBlockRenderer$AmbientOcclusionFace")
//#endif
//#endif
public abstract class FilteredLightAoMixin {
    //#if MC >= 26.1
    @WrapOperation(method="prepareQuadAmbientOcclusion",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/block/BlockAndTintGetter;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    //#else
    //$$ @WrapOperation(method="calculate",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/BlockAndTintGetter;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    //#endif
    private BlockState halfmasa$occlusion(BlockAndTintGetter view, BlockPos pos, Operation<BlockState> original) {
        var state = original.call(view,pos);
        //#if MC >= 1.21.5
        return view instanceof RenderSectionRegion ? FilteredLighting.sampleState(state) : state;
        //#else
        //$$ return view instanceof RenderChunkRegion ? FilteredLighting.sampleState(state) : state;
        //#endif
    }
}
