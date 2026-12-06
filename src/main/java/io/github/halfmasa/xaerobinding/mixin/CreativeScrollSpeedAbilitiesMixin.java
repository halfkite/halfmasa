package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.1
import io.github.halfmasa.xaerobinding.feature.CreativeScrollSpeed;
import net.minecraft.world.entity.player.Abilities;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(Abilities.class)
public abstract class CreativeScrollSpeedAbilitiesMixin
{
    @WrapMethod(method = "getFlyingSpeed()F")
    private float halfmasa$applyFlightMultiplier(Operation<Float> original)
    {
        return CreativeScrollSpeed.INSTANCE.effectiveSpeed((Abilities) (Object) this, original.call());
    }
}
//#endif
