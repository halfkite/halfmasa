package io.github.halfmasa.xaerobinding.mixin.voxy;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionOverlay;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.WorldSection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import me.cortex.voxy.client.core.rendering.GeometryCache;
import me.cortex.voxy.client.core.rendering.SectionUpdateRouter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.rendering.hierachical.AsyncNodeManager", remap = false)
public abstract class PredictNodesMixin implements PredictionOverlay.Nodes
{
    @Shadow @Final private SectionUpdateRouter router;
    @Shadow @Final private GeometryCache geometryCache;
    @Shadow public abstract void worldEvent(WorldSection section, int flags, int neighbours);

    @Redirect(method = "run", at = @At(value = "INVOKE",
            target = "Lme/cortex/voxy/common/world/WorldSection;getNonEmptyChildren()B"))
    private byte halfmasa$children(WorldSection section)
    {
        return PredictionOverlay.children(this, section);
    }

    @Override
    public Object halfmasa$router() { return router; }

    @Override
    public void halfmasa$invalidate(WorldEngine engine, long key)
    {
        geometryCache.clear(key);
        if (router.get(key) == 0) return;
        WorldSection section = engine.acquire(key);
        try
        {
            worldEvent(section, WorldEngine.UPDATE_TYPE_BLOCK_BIT | WorldEngine.UPDATE_TYPE_CHILD_EXISTENCE_BIT, 0);
        }
        finally { section.release(); }
    }
}
//#endif
