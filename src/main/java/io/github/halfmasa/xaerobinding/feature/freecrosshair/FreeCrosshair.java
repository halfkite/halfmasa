package io.github.halfmasa.xaerobinding.feature.freecrosshair;

//#if MC >= 1.21.1
import fi.dy.masa.malilib.hotkeys.KeyAction;
import io.github.halfmasa.xaerobinding.compat.MinecraftClientCompat;
import io.github.halfmasa.xaerobinding.config.Configs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;

/** Main-client-thread state. The OS cursor stays grabbed. */
public final class FreeCrosshair {
    private static double x = .5, y = .5;
    private static boolean active, holdRequested;
    private static long lastFrame;
    private static ClientLevel lastLevel;
    private static LocalPlayer lastPlayer;

    private FreeCrosshair() {}

    public static void registerHotkeys() {
        Configs.FREE_CROSSHAIR.getKeybind().setCallback((action, key) -> {
            if (action != KeyAction.PRESS || !eligible(Minecraft.getInstance())) return false;
            Configs.FREE_CROSSHAIR.setBooleanValue(!Configs.FREE_CROSSHAIR.getBooleanValue());
            return true;
        });
        Configs.FREE_CROSSHAIR_HOLD.getKeybind().setCallback((action, key) -> {
            if (action == KeyAction.RELEASE) {
                holdRequested = false;
                return true;
            }
            if (action == KeyAction.PRESS && eligible(Minecraft.getInstance())) {
                holdRequested = true;
                return true;
            }
            return false;
        });
    }

    private static boolean eligible(Minecraft mc) {
        return mc.level != null && mc.player != null && mc.player.isAlive()
                && !mc.player.isSleeping() && mc.getCameraEntity() != null
                && (mc.getCameraEntity() == mc.player || mc.player.isSpectator())
                && MinecraftClientCompat.getScreen(mc) == null
                && mc.isWindowActive() && !mc.isPaused()
                && mc.mouseHandler.isMouseGrabbed();
    }

    public static boolean isActive() {
        return active && eligible(Minecraft.getInstance());
    }

    public static void onScreenOpening() {
        if (Configs.FREE_CROSSHAIR_DISABLE_GUI.getBooleanValue()) {
            Configs.FREE_CROSSHAIR.setBooleanValue(false);
        }
        holdRequested = false;
        resetCursor();
    }

    private static void resetCursor() {
        active = false;
        x = y = .5;
        lastFrame = 0L;
    }

    /** Called once per mouse update, even when no mouse movement occurred. */
    public static boolean update(Minecraft mc, double dx, double dy) {
        if (mc.level != lastLevel || mc.player != lastPlayer) {
            if (lastLevel != null || lastPlayer != null) {
                Configs.FREE_CROSSHAIR.setBooleanValue(false);
                holdRequested = false;
            }
            resetCursor();
            lastLevel = mc.level;
            lastPlayer = mc.player;
        }
        if (!eligible(mc)) {
            if (!mc.isWindowActive() || mc.player == null || !mc.player.isAlive()) {
                if (active) Configs.FREE_CROSSHAIR.setBooleanValue(false);
            }
            holdRequested = false;
            resetCursor();
            return false;
        }
        // Poll as well as listening to RELEASE, so focus loss cannot stick the hold key.
        if (!Configs.FREE_CROSSHAIR_HOLD.getKeybind().isKeybindHeld()) holdRequested = false;
        if (!Configs.FREE_CROSSHAIR.getBooleanValue() && !holdRequested) {
            resetCursor();
            return false;
        }
        long now = System.nanoTime();
        if (!active) {
            x = y = .5;
            active = true;
            lastFrame = now;
            return true; // discard the activation frame's accumulated delta
        }
        double dt = Math.clamp((now - lastFrame) * 1e-9, 0.0, .05);
        lastFrame = now;
        int w = Math.max(1, mc.getWindow().getScreenWidth());
        int h = Math.max(1, mc.getWindow().getScreenHeight());
        double gain = Configs.FREE_CROSSHAIR_SENSITIVITY.getDoubleValue();
        double mx = Math.min(.1, 8.0 / Math.max(1, mc.getWindow().getGuiScaledWidth()));
        double my = Math.min(.1, 8.0 / Math.max(1, mc.getWindow().getGuiScaledHeight()));
        x = Math.clamp(x + dx * gain / w, mx, 1 - mx);
        y = Math.clamp(y + dy * gain / h, my, 1 - my);
        double edge = Configs.FREE_CROSSHAIR_EDGE.getDoubleValue();
        double exponent = Configs.FREE_CROSSHAIR_EXPONENT.getDoubleValue();
        double max = Configs.FREE_CROSSHAIR_SPEED.getIntegerValue();
        double yaw = edgePower(x, mx, edge, exponent) * max;
        double pitch = edgePower(y, my, edge, exponent) * max;
        if (mc.options.getCameraType().isMirrored()) pitch = -pitch;
        if (Configs.FREE_CROSSHAIR_INVERT_Y.getBooleanValue()) pitch = -pitch;
        double length = Math.hypot(yaw, pitch);
        if (length > max) { yaw *= max / length; pitch *= max / length; }
        if (yaw != 0 || pitch != 0) mc.player.turn(yaw * dt / .15, pitch * dt / .15);
        return true;
    }

    public static double edgePower(double p, double margin, double edge, double exponent) {
        double distance = Math.abs(p - .5);
        double start = .5 - edge;
        if (distance <= start) return 0;
        double ratio = Math.clamp((distance - start) / Math.max(.001, edge - margin), 0, 1);
        return Math.copySign(Math.pow(ratio, exponent), p - .5);
    }

    public static double x() { return x; }
    public static double y() { return y; }
}
//#endif
