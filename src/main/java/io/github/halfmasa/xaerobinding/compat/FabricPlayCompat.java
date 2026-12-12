package io.github.halfmasa.xaerobinding.compat;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Fabric renamed the directional play registries in Minecraft 26.x. */
public final class FabricPlayCompat
{
    private FabricPlayCompat() {}

    /** The public registry exposes registration only. Fabric 26.4 looks up codecs by identifier. */
    public static boolean hasCodec(PayloadTypeRegistry<?> registry, CustomPacketPayload.Type<?> type)
            throws ReflectiveOperationException
    {
        //#if MC >= 26.4
        //$$ return registry.getClass().getMethod("get", net.minecraft.resources.Identifier.class).invoke(registry, type.id()) != null;
        //#else
        return registry.getClass().getMethod("get", CustomPacketPayload.Type.class).invoke(registry, type) != null;
        //#endif
    }

    public static PayloadTypeRegistry<RegistryFriendlyByteBuf> serverboundPlay()
    {
        //#if MC >= 26.0
        return PayloadTypeRegistry.serverboundPlay();
        //#else
        //$$ return PayloadTypeRegistry.playC2S();
        //#endif
    }

    public static PayloadTypeRegistry<RegistryFriendlyByteBuf> clientboundPlay()
    {
        //#if MC >= 26.0
        return PayloadTypeRegistry.clientboundPlay();
        //#else
        //$$ return PayloadTypeRegistry.playS2C();
        //#endif
    }
}
