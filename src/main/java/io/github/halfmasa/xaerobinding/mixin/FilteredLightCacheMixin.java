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
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

//#if MC >= 26.1
@Mixin(BlockModelLighter.Cache.class)
//#else
//$$ @Mixin(targets="net.minecraft.client.renderer.block.ModelBlockRenderer$Cache")
//#endif
public abstract class FilteredLightCacheMixin {
    //#if MC >= 26.1
    @ModifyReturnValue(method="getLightCoords",at=@At("RETURN"))
    //#else
    //$$ @ModifyReturnValue(method="getLightColor",at=@At("RETURN"))
    //#endif
    private int halfmasa$brightness(int original, BlockState state, BlockAndTintGetter view, BlockPos pos) {
        //#if MC >= 1.21.5
        return view instanceof RenderSectionRegion ? FilteredLighting.sample(pos,original) : original;
        //#else
        //$$ return view instanceof RenderChunkRegion ? FilteredLighting.sample(pos,original) : original;
        //#endif
    }
}
