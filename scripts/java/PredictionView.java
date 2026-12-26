package io.github.halfmasa.voxysmoke;

import io.github.halfmasa.xaerobinding.config.Configs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/** Optional screenshot fixture, run only in the disposable singleplayer world after timing. */
final class PredictionView {
    private static int phase, tick;

    static boolean step(Minecraft mc) {
        int time = mc.player.tickCount;
        if (phase == 0) {
            mc.getConnection().sendCommand("gamemode spectator");
            mc.getConnection().sendCommand("tp @s 768 135 -548 180 14");
            tick = time;
            phase++;
        } else if (phase == 1 && time - tick > 60) {
            VoxySmoke.check(mc.player.isSpectator() && Math.abs(mc.player.getX() - 768) < 1, "preview camera");
            mc.gui.hud.getChat().clearMessages(false);
            phase++;
        } else if (phase == 2 && time - tick > 180) {
            capture(mc, "prediction-trees.png");
            Configs.VOXY_PREDICT_TREES.setBooleanValue(false);
            tick = time;
            phase++;
        } else if (phase == 3 && time - tick > 180) {
            capture(mc, "prediction-terrain.png");
            tick = time;
            phase++;
        }
        return phase == 4 && time - tick > 20;
    }

    private static void capture(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1,
                message -> System.out.println("VOXY_SMOKE VIEW " + message.getString()));
    }
}
