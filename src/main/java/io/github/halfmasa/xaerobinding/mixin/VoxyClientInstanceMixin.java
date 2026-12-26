package io.github.halfmasa.xaerobinding.mixin;

//#if MC == 26.3
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.halfmasa.xaerobinding.XaeroWorldBinding;
import io.github.halfmasa.xaerobinding.binding.WorldBindingStore;
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyCacheActions;
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyCompactStorage;
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyPaths;
import me.cortex.voxy.common.config.ConfigBuildCtx;
import me.cortex.voxy.common.config.section.SectionStorage;
import me.cortex.voxy.common.config.section.SectionStorageConfig;
import me.cortex.voxy.commonImpl.WorldIdentifier;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.io.IOException;
import java.nio.file.Path;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.VoxyClientInstance", remap = false)
public abstract class VoxyClientInstanceMixin
{
    @Shadow @Final private Path basePath;

    @ModifyReturnValue(method = "getBasePath", at = @At("RETURN"))
    private static Path halfmasa$chooseStorageRoot(Path original)
    {
        try
        {
            return VoxyPaths.resolve(original, Minecraft.getInstance().gameDirectory.toPath(),
                    WorldBindingStore.getSingleplayerWorldRoot(), Configs.VOXY_EXTERNAL_STORAGE.getBooleanValue(),
                    Configs.VOXY_COMPACT_STORAGE.getBooleanValue(), Configs.VOXY_SURFACE_ONLY.getBooleanValue());
        }
        catch (IOException e)
        {
            XaeroWorldBinding.LOGGER.warn("Cannot switch Voxy storage, keeping the original path {}", original, e);
            return original;
        }
    }

    // Use the path chosen at login even if options change while travelling to another dimension.
    @WrapOperation(method = "createStorage", at = @At(value = "INVOKE",
            target = "Lme/cortex/voxy/common/config/section/SectionStorageConfig;build(Lme/cortex/voxy/common/config/ConfigBuildCtx;)Lme/cortex/voxy/common/config/section/SectionStorage;"))
    private SectionStorage halfmasa$openStorage(SectionStorageConfig config, ConfigBuildCtx context,
                                               Operation<SectionStorage> original, @Local(argsOnly = true) WorldIdentifier id)
    {
        VoxyCacheActions.activated(this.basePath);
        if (VoxyPaths.isCompact(this.basePath))
        {
            VoxyCompactStorage storage = VoxyCompactStorage.open(config, context,
                    Level.OVERWORLD.equals(id.key) && VoxyPaths.isSurface(this.basePath));
            if (storage != null) return storage;
            XaeroWorldBinding.LOGGER.warn("Unsupported custom Voxy backend, using its original serializer");
        }
        return original.call(config, context);
    }
}
//#endif
