package io.github.halfmasa.xaerobinding.mixin;

//#if MC < 26.1.2
//$$ import net.minecraft.client.Camera;
//$$ import net.minecraft.client.renderer.GameRenderer;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.gen.Invoker;
//$$
//$$ @Mixin(GameRenderer.class)
//$$ public interface FreeCrosshairFovAccessor
//$$ {
//$$     @Invoker("getFov")
    //#if MC > 1.21.1
//$$     float halfmasa$getCrosshairFov(Camera camera, float delta, boolean useSettings);
    //#else
//$$     double halfmasa$getCrosshairFov(Camera camera, float delta, boolean useSettings);
    //#endif
//$$ }
//#endif
