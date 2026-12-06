package io.github.halfmasa.xaerobinding.feature;

//#if MC >= 1.21.1
import io.github.halfmasa.xaerobinding.compat.MinecraftClientCompat;
import io.github.halfmasa.xaerobinding.compat.TweakerooFlightCompat;
import io.github.halfmasa.xaerobinding.config.Configs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Abilities;

import java.util.Locale;

/** Process-local flight multiplier. Never modifies Abilities or sends packets. */
public final class CreativeScrollSpeed
{
    public static final CreativeScrollSpeed INSTANCE = new CreativeScrollSpeed();
    private enum Mode { NONE, CREATIVE, SPECTATOR, FREE_CAMERA }

    private double multiplier = 1.0;

    private CreativeScrollSpeed() {}

    private static Mode currentMode(Minecraft client)
    {
        LocalPlayer player = client.player;
        if (!Configs.CREATIVE_SCROLL_SPEED.getBooleanValue() || player == null
                || client.level == null || client.getConnection() == null) return Mode.NONE;
        if (TweakerooFlightCompat.isFreeCamera(client.getCameraEntity())) return Mode.FREE_CAMERA;
        if (player.isSpectator()) return Mode.SPECTATOR;
        if (player.isCreative() && player.isAlive() && player.getAbilities().flying
                && !player.isFallFlying() && client.getCameraEntity() == player) return Mode.CREATIVE;
        return Mode.NONE;
    }

    private static double clamp(double value)
    {
        double min = Configs.CREATIVE_SCROLL_SPEED_MIN.getDoubleValue();
        double max = Configs.CREATIVE_SCROLL_SPEED_MAX.getDoubleValue();
        if (!Double.isFinite(min)) min = 0.1;
        if (!Double.isFinite(max)) max = 4.0;
        min = Math.max(0.05, Math.min(1.0, min));
        max = Math.max(1.0, Math.min(20.0, max));
        return Math.max(min, Math.min(max, Double.isFinite(value) ? value : 1.0));
    }

    private static boolean canHandleInput(Minecraft client, Mode mode)
    {
        return mode != Mode.NONE && MinecraftClientCompat.getScreen(client) == null
                && client.mouseHandler.isMouseGrabbed() && client.isWindowActive()
                //#if MC >= 26.2
                && client.gui.overlay() == null
                && !(client.player.isSpectator() && client.gui.hud.getSpectatorGui().isMenuActive());
                //#else
                //$$ && client.getOverlay() == null
                //$$ && !(client.player.isSpectator() && client.gui.getSpectatorGui().isMenuActive());
                //#endif
    }

    public boolean replacesSpectatorScroll(Minecraft client)
    {
        return Configs.CREATIVE_SCROLL_SPEED.getBooleanValue() && client.player != null && client.player.isSpectator();
    }

    /** Called after vanilla has applied its wheel sensitivity and accumulated whole steps. */
    public boolean onScroll(Minecraft client, int verticalSteps)
    {
        Mode mode = currentMode(client);
        if (verticalSteps == 0 || !canHandleInput(client, mode)) return false;
        boolean held = Configs.CREATIVE_SCROLL_SPEED_MODIFIER.getKeybind().isKeybindHeld();
        boolean require = Configs.CREATIVE_SCROLL_SPEED_REQUIRE_MODIFIER.getBooleanValue();
        if (mode != Mode.SPECTATOR && held != require) return false;
        double step = Configs.CREATIVE_SCROLL_SPEED_STEP.getDoubleValue();
        if (!Double.isFinite(step) || step <= 0) step = 0.1;
        double old = clamp(multiplier);
        multiplier = clamp(old + verticalSteps * step);
        if (Double.compare(old, multiplier) != 0) showSpeed(client);
        // Consume even at the limit so the hotbar never changes accidentally.
        return true;
    }

    /** Only the local player's own ability read on the client thread is affected. */
    public float effectiveSpeed(Abilities abilities, float original)
    {
        if (!Configs.CREATIVE_SCROLL_SPEED.getBooleanValue()) return original;
        Minecraft client = Minecraft.getInstance();
        if (client == null || !client.isSameThread() || client.player == null
                || client.player.getAbilities() != abilities) return original;
        Mode mode = currentMode(client);
        return mode == Mode.CREATIVE || mode == Mode.SPECTATOR ? (float) (original * clamp(multiplier)) : original;
    }

    public double effectiveCameraSpeed(double original)
    {
        if (!Configs.CREATIVE_SCROLL_SPEED.getBooleanValue()) return original;
        Minecraft client = Minecraft.getInstance();
        if (!client.isSameThread()) return original;
        return currentMode(client) == Mode.FREE_CAMERA ? original * clamp(multiplier) : original;
    }

    public boolean resetSpeed()
    {
        Minecraft client = Minecraft.getInstance();
        if (!canHandleInput(client, currentMode(client))) return false;
        multiplier = 1.0;
        showSpeed(client);
        return true;
    }

    private void showSpeed(Minecraft client)
    {
        if (!Configs.CREATIVE_SCROLL_SPEED_MESSAGE.getBooleanValue()) return;
        Component message = Component.translatable("halfmasa.message.creativeScrollSpeed",
                String.format(Locale.ROOT, "%.2f", clamp(multiplier)));
        //#if MC >= 26.2
        client.gui.hud.setOverlayMessage(message, false);
        //#else
        //$$ client.gui.setOverlayMessage(message, false);
        //#endif
    }
}
//#endif
