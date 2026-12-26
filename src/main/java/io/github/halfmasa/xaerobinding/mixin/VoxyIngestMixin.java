package io.github.halfmasa.xaerobinding.mixin;

//#if MC == 26.3
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import io.github.halfmasa.xaerobinding.feature.voxy.VoxySurfaceBatch;
import me.cortex.voxy.common.voxelization.VoxelizedSection;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.other.Mapper;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.ConcurrentLinkedDeque;

@Pseudo
@Mixin(targets = "me.cortex.voxy.common.world.service.VoxelIngestService", remap = false)
public abstract class VoxyIngestMixin
{
    // One shared batch per enqueue, even when another update for the same chunk overlaps in time.
    // The pinned version enqueues each non-null section.
    @WrapOperation(method = "enqueueIngest", at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/ConcurrentLinkedDeque;add(Ljava/lang/Object;)Z"))
    private boolean halfmasa$attach(ConcurrentLinkedDeque<?> queue, Object task, Operation<Boolean> original,
                                    @Local(argsOnly = true) WorldEngine world, @Local(argsOnly = true) LevelChunk chunk,
                                    @Share("surface") LocalRef<VoxySurfaceBatch> batch)
    {
        if (VoxySurfaceBatch.enabled(world))
        {
            if (batch.get() == null)
            {
                int count = 0;
                for (var section : chunk.getSections()) if (section != null) count++;
                batch.set(new VoxySurfaceBatch(count));
            }
            batch.get().attach((VoxySurfaceBatch.Job) task);
        }
        return original.call(queue, task);
    }

    // Uploads and block changes can carry one section only. Treat both vertical edges as
    // unresolved, so a partial update cannot seal an opening into the next section.
    @WrapOperation(method = "rawIngest0", at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/ConcurrentLinkedDeque;add(Ljava/lang/Object;)Z"))
    private boolean halfmasa$attachSingle(ConcurrentLinkedDeque<?> queue, Object task, Operation<Boolean> original)
    {
        VoxySurfaceBatch.Job job = (VoxySurfaceBatch.Job) task;
        if (VoxySurfaceBatch.enabled(job.world())) new VoxySurfaceBatch(1).attach(job);
        return original.call(queue, task);
    }

    @ModifyExpressionValue(method = "processJob", at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/ConcurrentLinkedDeque;pop()Ljava/lang/Object;"))
    private Object halfmasa$readBatch(Object task, @Share("surface") LocalRef<VoxySurfaceBatch> batch)
    {
        batch.set(((VoxySurfaceBatch.Job) task).halfmasa$getBatch());
        return task;
    }

    @WrapWithCondition(method = "processJob", at = @At(value = "INVOKE",
            target = "Lme/cortex/voxy/common/voxelization/WorldVoxilizedSectionMipper;mipSection(Lme/cortex/voxy/common/voxelization/VoxelizedSection;Lme/cortex/voxy/common/world/other/Mapper;)V"))
    private boolean halfmasa$deferMips(VoxelizedSection section, Mapper mapper,
                                        @Share("surface") LocalRef<VoxySurfaceBatch> batch)
    {
        return batch.get() == null;
    }

    @WrapOperation(method = "processJob", at = @At(value = "INVOKE",
            target = "Lme/cortex/voxy/common/world/WorldUpdater;insertUpdate(Lme/cortex/voxy/common/world/WorldEngine;Lme/cortex/voxy/common/voxelization/VoxelizedSection;)V"))
    private void halfmasa$applySurface(WorldEngine world, VoxelizedSection section, Operation<Void> original,
                                       @Share("surface") LocalRef<VoxySurfaceBatch> batch)
    {
        VoxySurfaceBatch group = batch.get();
        if (group == null) original.call(world, section);
        else if (group.collect(section)) group.commit(world);
    }
}
//#endif
