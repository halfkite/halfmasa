package io.github.halfmasa.xaerobinding.feature.logger;

//#if MC >= 1.21.1
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;

/** Loaded only when the optional Fabric message API module is present. */
public final class LoggerMessageBridge {
    private static boolean initialized;
    private LoggerMessageBridge() {}
    public static void initialize() {
        if (initialized) return;
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            Minecraft client = Minecraft.getInstance();
            return overlay || !client.isSameThread()
                    || !AutoLoggerSubscription.INSTANCE.onSystemMessage(client, message);
        });
        AutoLoggerSubscription.INSTANCE.markReceiverReady();
        initialized = true;
    }
}
//#endif
