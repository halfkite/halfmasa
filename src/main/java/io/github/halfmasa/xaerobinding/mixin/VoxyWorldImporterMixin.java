package io.github.halfmasa.xaerobinding.mixin;

//#if MC == 26.3
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyCompactStorage;
import io.github.halfmasa.xaerobinding.feature.voxy.VoxySurfaceBatch;
import it.unimi.dsi.fastutil.HashCommon;
import me.cortex.voxy.common.voxelization.VoxelizedSection;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.other.Mapper;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.atomic.AtomicLongArray;

@Pseudo
@Mixin(targets = "me.cortex.voxy.commonImpl.importers.WorldImporter", remap = false)
public abstract class VoxyWorldImporterMixin
{
    @Shadow @Final private WorldEngine world;

    // Bounded to 64 KiB per import even for very large maps. Collisions only cause another check.
    @Unique private final AtomicLongArray halfmasa$parents = new AtomicLongArray(64 * 1024 / Long.BYTES);

    @Unique private final ThreadLocal<VoxySurfaceBatch> halfmasa$column = new ThreadLocal<>();

    @WrapMethod(method = "importChunkNBT")
    private void halfmasa$importColumn(CompoundTag tag, int regionX, int regionZ, Operation<Void> original)
    {
        if (!VoxySurfaceBatch.enabled(this.world))
        {
            original.call(tag, regionX, regionZ);
            return;
        }
        VoxySurfaceBatch batch = new VoxySurfaceBatch(0);
        this.halfmasa$column.set(batch);
        try
        {
            original.call(tag, regionX, regionZ);
            batch.commit(this.world);
        }
        finally
        {
            this.halfmasa$column.remove();
        }
    }

    @WrapWithCondition(method = "importSectionNBT", at = @At(value = "INVOKE",
            target = "Lme/cortex/voxy/common/voxelization/WorldVoxilizedSectionMipper;mipSection(Lme/cortex/voxy/common/voxelization/VoxelizedSection;Lme/cortex/voxy/common/world/other/Mapper;)V"))
    private boolean halfmasa$deferMips(VoxelizedSection section, Mapper mapper)
    {
        return !VoxySurfaceBatch.enabled(this.world) || this.halfmasa$column.get() == null;
    }

    @WrapOperation(method = "importSectionNBT", at = @At(value = "INVOKE",
            target = "Lme/cortex/voxy/common/world/WorldUpdater;insertUpdate(Lme/cortex/voxy/common/world/WorldEngine;Lme/cortex/voxy/common/voxelization/VoxelizedSection;)V"))
    private void halfmasa$applySection(WorldEngine engine, VoxelizedSection section, Operation<Void> original)
    {
        if (VoxySurfaceBatch.enabled(engine))
        {
            VoxySurfaceBatch batch = this.halfmasa$column.get();
            if (batch != null)
            {
                batch.collect(section);
                return;
            }
        }
        else halfmasa$checkOldParents(section.x, section.y, section.z);
        original.call(engine, section);
    }

    @Unique
    private void halfmasa$checkOldParents(int x, int y, int z)
    {
        if (!(this.world.storage instanceof VoxyCompactStorage compact)) return;
        for (int level = 1; level <= WorldEngine.MAX_LOD_LAYER; level++)
        {
            // One L0 section spans two Minecraft sections along each axis. Parent keys are never zero.
            int shift = level + 1;
            long key = WorldEngine.getWorldSectionId(level, x >> shift, y >> shift, z >> shift);
            int slot = (int) HashCommon.mix(key) & (this.halfmasa$parents.length() - 1);
            if (this.halfmasa$parents.get(slot) == key || this.halfmasa$parents.getAndSet(slot, key) == key) break;
            compact.checkImportedParent(this.world, key);
        }
    }
}
//#endif
