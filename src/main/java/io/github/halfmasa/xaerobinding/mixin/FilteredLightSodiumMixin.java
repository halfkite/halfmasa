package io.github.halfmasa.xaerobinding.mixin;

import io.github.halfmasa.xaerobinding.feature.renderfilter.FilteredLighting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//#if MC >= 26.1
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.util.LightCoordsUtil;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.caffeinemc.mods.sodium.client.model.light.data.LightDataAccess;

@Mixin(value=LightDataAccess.class,remap=false)
public abstract class FilteredLightSodiumMixin {
    @WrapOperation(method="compute",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/block/BlockAndTintGetter;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState halfmasa$occlusion(BlockAndTintGetter view, BlockPos pos, Operation<BlockState> original) {
        var state = original.call(view,pos);
        return view instanceof LevelSlice ? FilteredLighting.sampleState(state) : state;
    }

    //#if MC >= 26.2
    @WrapOperation(method="compute",at=@At(value="INVOKE",target="Lnet/minecraft/util/LightCoordsUtil;getLightCoords(Lnet/minecraft/util/LightCoordsUtil$BrightnessGetter;Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I"))
    private int halfmasa$light(LightCoordsUtil.BrightnessGetter getter, BlockAndLightGetter view,
    //#else
    //$$ @WrapOperation(method="compute",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/LevelRenderer;getLightCoords(Lnet/minecraft/client/renderer/LevelRenderer$BrightnessGetter;Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I"))
    //$$ private int halfmasa$light(net.minecraft.client.renderer.LevelRenderer.BrightnessGetter getter, BlockAndLightGetter view,
    //#endif
            BlockState state, BlockPos pos, Operation<Integer> original) {
        int packed = original.call(getter,view,state,pos);
        return view instanceof LevelSlice ? FilteredLighting.sample(pos,packed) : packed;
    }
}
//#else
//$$ import net.minecraft.world.level.BlockAndTintGetter;
//$$ import net.minecraft.client.renderer.LightTexture;
//$$ import org.spongepowered.asm.mixin.Shadow;
//$$ import org.spongepowered.asm.mixin.Pseudo;
//$$ import com.llamalad7.mixinextras.injector.ModifyReturnValue;

//$$ @Pseudo
//$$ @Mixin(targets="net.caffeinemc.mods.sodium.client.model.light.data.LightDataAccess", remap=false)
//$$ public abstract class FilteredLightSodiumMixin {
//$$     @Shadow protected BlockAndTintGetter level;

//$$     @WrapOperation(method="compute",at=@At(value="INVOKE",target="Lnet/minecraft/class_1920;method_8320(Lnet/minecraft/class_2338;)Lnet/minecraft/class_2680;"),require=0)
//$$     private BlockState halfmasa$occlusion(BlockAndTintGetter view, BlockPos pos, Operation<BlockState> original) {
//$$         var state = original.call(view,pos);
//$$         return halfmasa$isChunk() ? FilteredLighting.sampleState(state) : state;
//$$     }

//$$     private boolean halfmasa$isChunk() {
//$$         return FilteredLighting.active() && level != null && level.getClass().getName().equals("net.caffeinemc.mods.sodium.client.world.LevelSlice");
//$$     }

//$$     @ModifyReturnValue(method="compute",at=@At("RETURN"))
//$$     private int halfmasa$light(int data, int x, int y, int z) {
//$$         if (!halfmasa$isChunk()) return data;
//$$         // Sodium packs block and sky in the lowest two nibbles. Keep the remaining flags and AO.
//$$         int original = LightTexture.pack(data & 15, data >> 4 & 15);
//$$         int light = FilteredLighting.sample(new BlockPos(x,y,z), original);
//$$         return (data & ~255) | LightTexture.block(light) | (LightTexture.sky(light) << 4);
//$$     }
//$$ }
//#endif
