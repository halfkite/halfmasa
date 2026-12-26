package io.github.halfmasa.xaerobinding.feature.voxy;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.XaeroWorldBinding;
import me.cortex.voxy.common.world.WorldEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** One client import task. Voxy can finish reading before its save queue has drained. */
public final class VoxyImportReport
{
    private final ClientLevel level = Minecraft.getInstance().level;
    private final VoxyCompactStorage storage;
    private final VoxyCompactStorage.Stats start;
    private final long airAtStart;

    public VoxyImportReport(WorldEngine engine)
    {
        // The actual engine survives settings changes until Voxy reopens the world.
        this.storage = engine.storage instanceof VoxyCompactStorage compact ? compact : null;
        this.start = this.storage == null ? null : this.storage.snapshot();
        this.airAtStart = this.storage == null ? 0 : this.storage.filledAir();
        String mode = this.storage == null ? "native" : this.storage.surfaceEnabled() ? "surface" : "compact";
        XaeroWorldBinding.LOGGER.info("Voxy import started: mode={}", mode);
        this.message("halfmasa.voxy.import." + mode);
    }

    public void finish()
    {
        if (this.storage == null) return;
        var stats = this.storage.snapshot().since(this.start);
        long nativeWrites = stats.writes() - stats.compact();
        XaeroWorldBinding.LOGGER.info("Voxy import window: writes={}, compact={}, native={}, nativeBytes={}, writtenBytes={}",
                stats.writes(), stats.compact(), nativeWrites, stats.nativeBytes(), stats.writtenBytes());
        if (this.storage.surfaceEnabled())
        {
            long filled = this.storage.filledAir() - this.airAtStart;
            XaeroWorldBinding.LOGGER.info("Voxy import surface: {} air voxels filled", filled);
            this.message("halfmasa.voxy.import.air", String.format(Locale.ROOT, "%,d", filled));
        }
        if (stats.writes() == 0)
        {
            this.message("halfmasa.voxy.import.pending");
            return;
        }
        double saved = 100.0 * (stats.nativeBytes() - stats.writtenBytes()) / stats.nativeBytes();
        this.message("halfmasa.voxy.import.stats", stats.writes(), stats.compact(), nativeWrites,
                bytes(stats.nativeBytes()), bytes(stats.writtenBytes()), String.format(Locale.ROOT, "%.2f%%", saved));
    }

    private static String bytes(long size)
    {
        if (size < 1024) return size + " B";
        if (size < 1024 * 1024) return String.format(Locale.ROOT, "%.2f KiB", size / 1024.0);
        return String.format(Locale.ROOT, "%.2f MiB", size / (1024.0 * 1024));
    }

    private void message(String key, Object... arguments)
    {
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> {
            if (this.level != null && client.level == this.level)
                client.gui.hud.getChat().addClientSystemMessage(Component.translatable(key, arguments));
        });
    }
}
//#endif
