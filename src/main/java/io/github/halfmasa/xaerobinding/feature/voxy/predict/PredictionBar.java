package io.github.halfmasa.xaerobinding.feature.voxy.predict;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.mixin.voxy.PredictBossOverlayAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionPanel.text;

/** Client-thread only. Each task owns one entry alongside Voxy imports and server boss bars. */
final class PredictionBar
{
    private static final long REFRESH = TimeUnit.MILLISECONDS.toNanos(250);
    private static final long HOLD = TimeUnit.SECONDS.toNanos(2);
    private static Map<UUID, LerpingBossEvent> owner;
    private static LerpingBossEvent bar;
    private static long jobId, refreshAt, removeAt;
    private static String state;

    private PredictionBar() {}

    static void clear()
    {
        if (bar != null) owner.remove(bar.getId(), bar);
        owner = null;
        bar = null;
        state = null;
        removeAt = refreshAt = 0;
    }

    static void update(PredictionService.Status status)
    {
        if (!Configs.VOXY_PREDICT_BAR.getBooleanValue() || status.state().equals("stopped"))
        {
            clear();
            return;
        }
        long now = System.nanoTime();
        boolean terminal = status.state().equals("finished") || status.state().equals("failed");
        if (status.id() != jobId)
        {
            clear();
            jobId = status.id();
        }
        if (terminal && (bar == null || (removeAt != 0 && now >= removeAt)))
        {
            clear();
            return;
        }
        String next = status.state();
        if (next.equals("running") && status.done() == status.total()) next = "saving";
        if (next.equals(state) && now < refreshAt) return;
        refreshAt = now + REFRESH;
        state = next;
        if (terminal && removeAt == 0) removeAt = now + HOLD;
        var color = switch (state)
        {
            case "paused" -> BossBarColor.YELLOW;
            case "saving" -> BossBarColor.BLUE;
            case "failed" -> BossBarColor.RED;
            default -> BossBarColor.GREEN;
        };
        double ratio = Math.clamp((double) status.done() / Math.max(1, status.total()), 0, 1);
        var label = text("bar." + state, text(status.request().dimension()),
                String.format(Locale.ROOT, "%.1f%%", ratio < 1 ? Math.min(99.9, ratio * 100) : 100));
        var events = ((PredictBossOverlayAccess) Minecraft.getInstance().gui.hud.getBossOverlay()).halfmasa$predictionEvents();
        if (bar == null || owner != events)
        {
            if (bar != null) owner.remove(bar.getId(), bar);
            owner = events;
            bar = new LerpingBossEvent(UUID.randomUUID(), label, (float) ratio, color, BossBarOverlay.PROGRESS,
                    false, false, false);
        }
        else
        {
            bar.setName(label);
            bar.setColor(color);
            bar.setProgress((float) ratio);
        }
        events.putIfAbsent(bar.getId(), bar);
    }
}
//#endif
