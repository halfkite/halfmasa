package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.1
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.halfmasa.xaerobinding.compat.TweakerooMarkerParticles;
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.feature.HoldToShow;
import io.github.halfmasa.xaerobinding.feature.MarkerBlock;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ParticleEngine.class)
public abstract class TweakerooMarkerParticleEngineMixin
{
    @WrapMethod(method = "add(Lnet/minecraft/client/particle/Particle;)V")
    private void halfmasa$acceptSelectedMarkers(Particle particle, Operation<Void> original)
    {
        if (!Configs.INVISIBLE_BLOCKS.getBooleanValue()
                || !Configs.INVISIBLE_BYPASS_TWEAKEROO_PARTICLES.getBooleanValue())
        {
            original.call(particle);
            return;
        }
        boolean allow = particle instanceof MarkerBlock marker
                && HoldToShow.selectedMarker(marker.halfmasa$markerBlock()) && HoldToShow.invisibleVisible();
        TweakerooMarkerParticles.add(allow, () -> original.call(particle));
    }
}
//#endif
