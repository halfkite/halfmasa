package io.github.halfmasa.xaerobinding.mixin.voxy;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.feature.voxy.ui.VoxyVideoOptions;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionPageBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.config.SodiumConfigBuilder$Page", remap = false)
public abstract class VoxyConfigPageMixin
{
    @Shadow protected Component name;

    @Inject(method = "create", at = @At("RETURN"))
    private void halfmasa$addVoxyOptions(ConfigBuilder builder, @Coerce Object context,
                                         CallbackInfoReturnable<OptionPageBuilder> cir)
    {
        if (this.name.getContents() instanceof TranslatableContents name && "voxy.config.general".equals(name.getKey()))
        {
            cir.getReturnValue().addOptionGroup(VoxyVideoOptions.group(builder));
        }
    }
}
//#endif
