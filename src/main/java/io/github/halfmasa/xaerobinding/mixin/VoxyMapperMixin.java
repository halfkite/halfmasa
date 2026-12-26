package io.github.halfmasa.xaerobinding.mixin;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyCompactStorage;
import me.cortex.voxy.common.config.IMappingStorage;
import me.cortex.voxy.common.world.other.Mapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "me.cortex.voxy.common.world.other.Mapper", remap = false)
public abstract class VoxyMapperMixin
{
    @Inject(method = "<init>", at = @At("RETURN"))
    private void halfmasa$bindMapper(IMappingStorage storage, CallbackInfo ci)
    {
        if (storage instanceof VoxyCompactStorage compact) compact.bind((Mapper) (Object) this);
    }
}
//#endif
