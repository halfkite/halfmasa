package io.github.halfmasa.xaerobinding.mixin.voxy;

//#if MC == 26.3
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Climate exposes its RTree type to subclasses only. No vanilla search methods are modified. */
public abstract class PredictClimate extends Climate
{
    @Mixin(ParameterList.class)
    public interface Parameters
    {
        @Accessor("index")
        RTree<?> halfmasa$index();
    }

    @Mixin(RTree.class)
    public interface Tree
    {
        @Accessor("lastResult")
        ThreadLocal<?> halfmasa$lastResult();
    }
}
//#endif
