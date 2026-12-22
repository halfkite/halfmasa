package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.1
//#if MC < 1.21.3
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//$$ import net.minecraft.client.renderer.MultiBufferSource;
//#endif
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
//#if MC >= 1.21.3
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
//#endif
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.feature.ItemDespawnLabelState;
import io.github.halfmasa.xaerobinding.feature.ItemDespawnLabelRenderer;

//#if MC >= 1.21.3
@Mixin(ItemEntityRenderer.class)
//#else
//$$ @Mixin(net.minecraft.client.renderer.entity.EntityRenderDispatcher.class)
//#endif
public abstract class ItemDespawnLabelMixin
{
    //#if MC >= 1.21.3
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
    private void halfmasa$extractTimer(ItemEntity item, ItemEntityRenderState state, float partialTick, CallbackInfo ci)
    {
        //#if MC >= 1.21.10
        ((ItemDespawnLabelState) state).halfmasa$setDespawnLabel(ItemDespawnLabelRenderer.snapshot(item));
        //#else
        //$$ ((ItemDespawnLabelState) state).halfmasa$setDespawnLabel(ItemDespawnLabelRenderer.legacySnapshot(item));
        //#endif
    }

    // The dispatcher submits this snapshot after the model renderer returns.
    //#else
    // ItemPhysic may cancel the item renderer at HEAD. The dispatcher still owns the
    // translated entity pose immediately after the renderer returns.
    //$$ @Inject(method = "render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
    //$$         at = @At(value = "INVOKE", shift = At.Shift.AFTER,
    //$$                 target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    //$$ private void halfmasa$renderTimer(net.minecraft.world.entity.Entity entity, double x, double y, double z,
    //$$         float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci)
    //$$ {
    //$$     if (entity instanceof ItemEntity item && Configs.ITEM_DESPAWN_TIMER.getBooleanValue())
    //$$         ItemDespawnLabelRenderer.render(ItemDespawnLabelRenderer.legacySnapshot(item), pose, buffers, light);
    //$$ }
    //#endif
}
//#endif
