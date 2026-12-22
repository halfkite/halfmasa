package io.github.halfmasa.xaerobinding.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
//#if MC >= 1.21.10
import net.minecraft.client.renderer.SubmitNodeCollector;
//#if MC >= 26.0
import net.minecraft.client.renderer.state.level.CameraRenderState;
//#else
//$$ import net.minecraft.client.renderer.state.CameraRenderState;
//#endif
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#elseif MC >= 1.21.3
//$$ import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//$$ import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//$$ import net.minecraft.client.renderer.entity.EntityRenderer;
//$$ import io.github.halfmasa.xaerobinding.feature.ItemDespawnLabelRenderer;
//#endif
//#if MC < 1.21.10
//$$ import net.minecraft.client.renderer.MultiBufferSource;
//#endif
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
//#if MC >= 1.21.3
import io.github.halfmasa.xaerobinding.feature.ItemDespawnLabelState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
//#endif
//#if MC >= 1.21.10
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
//#if MC >= 1.21.1
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.entity.item.ItemEntity;

import io.github.halfmasa.xaerobinding.config.Configs;
//#endif
//#endif

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import io.github.halfmasa.xaerobinding.feature.EntityRenderAggregation;
//#if MC >= 1.21.10
import io.github.halfmasa.xaerobinding.feature.EntityGlowService;
//#endif

/**
 * Uses the same visibility boundary as Tweakeroo's entity rendering disable
 */
@Mixin(value = EntityRenderDispatcher.class, priority = 900)
public abstract class EntityRenderDispatcherAggregationMixin
{
    // Replacement item renderers can return early. The dispatcher still owns the
    // entity pose here, before shadows, fire and the final pose pop.
    //#if MC >= 1.21.10
    @Inject(method = "submit", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            //#if MC >= 26.0
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
            //#else
            //$$ target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V"))
            //#endif
    private void halfmasa$submitTimer(EntityRenderState state, CameraRenderState camera,
            double x, double y, double z, PoseStack pose, SubmitNodeCollector collector, CallbackInfo ci)
    {
        if (!(state instanceof ItemDespawnLabelState item)) return;
        var label = item.halfmasa$getDespawnLabel();
        if (label != null && Configs.ITEM_DESPAWN_TIMER.getBooleanValue())
            //#if MC >= 26.2
            collector.submitNameTag(pose, label.attachment(), 0, label.text(), label.throughWalls(), state.lightCoords, camera);
            //#else
            //$$ collector.submitNameTag(pose, label.attachment(), 0, label.text(), label.throughWalls(), state.lightCoords, state.distanceToCameraSq, camera);
            //#endif
    }
    //#elseif MC >= 1.21.3
    //$$ @WrapOperation(
    //#if MC >= 1.21.5
    //$$         method = "render(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V",
    //#else
    //$$         method = "render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V",
    //#endif
    //$$         at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    //$$ private void halfmasa$renderTimer(EntityRenderer<?, ?> renderer, EntityRenderState state,
    //$$         PoseStack pose, MultiBufferSource buffers, int light, Operation<Void> original)
    //$$ {
    //$$     original.call(renderer, state, pose, buffers, light);
    //$$     if (state instanceof ItemDespawnLabelState item)
    //$$         ItemDespawnLabelRenderer.render(item.halfmasa$getDespawnLabel(), pose, buffers, light);
    //$$ }
    //#endif

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void halfmasa_skipAggregatedEntity(
            Entity entity, Frustum frustum, double cameraX, double cameraY, double cameraZ,
            //#if MC < 26.3
            //#else
            float tickDelta,
            //#endif
            CallbackInfoReturnable<Boolean> cir)
    {
        if (
            //#if MC >= 1.21.1
            io.github.halfmasa.xaerobinding.feature.EntityRenderDisableService.shouldHide(entity) ||
            //#endif
            EntityRenderAggregation.getInstance().shouldHide(entity))
        {
            cir.setReturnValue(false);
        }
    }

    //#if MC >= 1.21.10
    @Inject(method = "extractEntity", at = @At("RETURN"))
    private <E extends Entity> void halfmasa_applyAggregationState(
            E entity, float partialTick, CallbackInfoReturnable<EntityRenderState> cir)
    {
        EntityRenderState state = cir.getReturnValue();
        //#if MC >= 1.21.1
        // Vanilla renders several copies for a single stacked ItemEntity. The
        // item switch should reduce that draw count even without a second entity.
        if (entity instanceof ItemEntity item && EntityRenderAggregation.isItemAggregationEnabled(item)
                && state instanceof ItemEntityRenderState itemState)
        {
            itemState.count = 1;
        }
        //#endif
        Component label = EntityRenderAggregation.getInstance().getLabel(entity);
        //#if MC >= 1.21.10
        if ((Object) state instanceof io.github.halfmasa.xaerobinding.feature.ItemDespawnLabelState itemLabel
                && itemLabel.halfmasa$getDespawnLabel() != null)
        {
            if (label != null)
            {
                var timer = itemLabel.halfmasa$getDespawnLabel();
                itemLabel.halfmasa$setDespawnLabel(new io.github.halfmasa.xaerobinding.feature.ItemDespawnLabelState.Label(
                        label.copy().append(" · ").append(timer.text()), halfmasa$aggregationAttachment(entity),
                        timer.throughWalls()));
                label = null;
            }
            EntityRenderAggregation.getInstance().trackLabel(entity, state);
        }
        //#endif
        if (label != null)
        {
            state.nameTag = label;
            state.nameTagAttachment = halfmasa$aggregationAttachment(entity);
            halfmasa_applyNeatName(state, label);
            //#if MC >= 1.21.1
            EntityRenderAggregation.getInstance().trackLabel(entity, state);
            //#endif
        }
        if (EntityRenderAggregation.getInstance().shouldHideModel(entity))
        {
            state.isInvisible = true;
        }
        //#if MC >= 1.21.10
        if (!state.isInvisible
                //#if MC >= 26.3
                && state.outlineColor == EntityRenderState.NO_OUTLINE
                //#else
                //$$ && state.outlineColor == 0
                //#endif
                && entity != net.minecraft.client.Minecraft.getInstance().player)
        {
            Integer color = EntityGlowService.resolve(entity);
            if (color != null) state.outlineColor = color;
        }
        //#endif
    }

    private static Vec3 halfmasa$aggregationAttachment(Entity entity)
    {
        boolean side = EntityRenderAggregation.isSideLabel(entity);
        return new Vec3(side ? entity.getBbWidth() * 0.5D + 0.35D : 0.0D,
                side ? entity.getBbHeight() * 0.5D : entity.getBbHeight() + 0.5D, 0.0D);
    }

    /**
     * Neat 26.2 renders its own name from NeatRenderState instead of the
     * vanilla EntityRenderState.nameTag field. Keep that optional field in
     * sync without linking halfmasa to Neat at compile time.
     */
    private static void halfmasa_applyNeatName(EntityRenderState state, Component label)
    {
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("neat"))
        {
            return;
        }

        try
        {
            Class<?> neatState = Class.forName("vazkii.neat.NeatRenderState");
            if (!neatState.isInstance(state)) return;
            neatState.getMethod("neat$setNameToRender", net.minecraft.util.FormattedCharSequence.class)
                    .invoke(state, label.getVisualOrderText());
        }
        catch (ReflectiveOperationException ignored)
        {
            // Neat is optional and its render-state API may change between
            // Minecraft versions. Vanilla rendering remains unaffected.
        }
    }
    //#elseif MC >= 1.21.2
    //$$ @Inject(method = "render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    //$$ private <E extends Entity> void halfmasa_skipAggregatedModel(
    //$$         E entity, double x, double y, double z, float tickDelta,
    //$$         PoseStack poseStack, MultiBufferSource buffers, int packedLight,
    //$$         org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci)
    //$$ {
    //$$     if (EntityRenderAggregation.getInstance().shouldHideModel(entity))
    //$$     {
    //$$         ci.cancel();
    //$$     }
    //$$ }
    //#else
    //$$ @Inject(method = "render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    //$$ private <E extends Entity> void halfmasa_skipAggregatedModel(
    //$$         E entity, double x, double y, double z, float yaw, float tickDelta,
    //$$         PoseStack poseStack, MultiBufferSource buffers, int packedLight,
    //$$         org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci)
    //$$ {
    //$$     if (EntityRenderAggregation.getInstance().shouldHideModel(entity))
    //$$     {
    //$$         ci.cancel();
    //$$     }
    //$$ }
    //#endif
}
