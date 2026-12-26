package io.github.halfmasa.xaerobinding.mixin;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.feature.voxy.VoxySurfaceBatch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = "me.cortex.voxy.common.world.service.VoxelIngestService$IngestSection", remap = false)
public abstract class VoxyIngestJobMixin implements VoxySurfaceBatch.Job
{
    @Unique private VoxySurfaceBatch halfmasa$batch;
    @Override public VoxySurfaceBatch halfmasa$getBatch() { return this.halfmasa$batch; }
    @Override public void halfmasa$setBatch(VoxySurfaceBatch batch) { this.halfmasa$batch = batch; }
}
//#endif
