package io.github.halfmasa.xaerobinding.mixin.voxy;

//#if MC == 26.3
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionPanel;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.VoxyCommands", remap = false)
public abstract class PredictCommandMixin
{
    @ModifyReturnValue(method = "register", at = @At("RETURN"))
    private static LiteralArgumentBuilder<FabricClientCommandSource> halfmasa$predict(
            LiteralArgumentBuilder<FabricClientCommandSource> voxy)
    {
        PredictionPanel.register(voxy);
        return voxy;
    }
}
//#endif
