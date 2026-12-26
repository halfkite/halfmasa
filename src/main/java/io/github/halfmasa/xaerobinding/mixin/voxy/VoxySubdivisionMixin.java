package io.github.halfmasa.xaerobinding.mixin.voxy;

//#if MC == 26.3
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.halfmasa.xaerobinding.config.Configs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.config.VoxyConfigMenu", remap = false)
public abstract class VoxySubdivisionMixin
{
    @Shadow private static float ln2subDiv(int step) { throw new AssertionError(); }

    // The inverse logarithm truncates some float values emitted by Voxy itself one step too low.
    // Only restore an exact forward match, leaving manually configured intermediate sizes alone.
    @ModifyReturnValue(method = "subDiv2ln", at = @At("RETURN"))
    private static int halfmasa$restoreSubdivisionStep(int step, float stored)
    {
        if (Configs.VOXY_NUMERIC_INPUT.getBooleanValue() && step >= 0 && step < 100 && ln2subDiv(step + 1) == stored)
        {
            return step + 1;
        }
        return step;
    }
}
//#endif
