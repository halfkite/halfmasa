package io.github.halfmasa.xaerobinding.feature.voxy;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.XaeroWorldBinding;
import io.github.halfmasa.xaerobinding.binding.WorldBindingStore;
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyCacheFiles.Entry;
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyCacheFiles.Operation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public final class VoxyCacheActions
{
    private static final SystemToast.SystemToastId NOTICE = new SystemToast.SystemToastId();
    private static volatile Path active;
    private static volatile Path busy;
    private static Request pending;

    private record Request(Path world, Path active, Operation action, Entry entry) {}

    private VoxyCacheActions() {}

    private static Component text(String key, Object... args)
    {
        return Component.translatable("halfmasa.voxy.cache." + key, args);
    }

    private static void notifyUser(String key)
    {
        SystemToast.addOrUpdate(Minecraft.getInstance().gui.toastManager(), NOTICE,
                Component.translatable("halfmasa.config.extensions.name.voxyGroup"), text(key));
    }

    public static void activated(Path path)
    {
        active = path.toAbsolutePath().normalize();
    }

    public static boolean open(boolean delete)
    {
        Minecraft client = Minecraft.getInstance();
        Screen parent = client.gui.screen();
        if (parent instanceof Picker || parent instanceof ConfirmScreen) return false;
        Path world = WorldBindingStore.getSingleplayerWorldRoot();
        if (world == null || active == null || busy != null)
        {
            notifyUser(busy != null ? "busy" : "unavailable");
            return false;
        }
        if (pending != null)
        {
            client.gui.setScreen(new ConfirmScreen(yes -> {
                if (yes) pending = null;
                client.gui.setScreen(parent);
            }, text("cancel_title"), text("cancel_detail", pending.entry.path().toString())));
            return true;
        }
        Picker picker = new Picker(parent, world, active, delete ? Operation.DELETE : Operation.COPY);
        client.gui.setScreen(picker);
        picker.scan(client.gameDirectory.toPath());
        return true;
    }

    public static void sessionStarted()
    {
        active = null;
        pending = null;
    }

    // Called only after a normal sessionEnd has drained the save queue and closed RocksDB.
    public static void sessionEnded()
    {
        Request request = pending;
        Path last = active;
        pending = null;
        active = null;
        if (request == null) return;
        if (!request.active.equals(last) || busy != null)
        {
            notifyUser("changed");
            return;
        }
        busy = request.world;
        Minecraft client = Minecraft.getInstance();
        Thread.ofPlatform().name("HalfMasa Voxy cache").daemon(false).start(() -> {
            try
            {
                VoxyCacheFiles.execute(request.action, request.entry, request.active);
                client.execute(() -> notifyUser(request.action == Operation.DELETE ? "deleted" : "copied"));
            }
            catch (IOException | RuntimeException error)
            {
                XaeroWorldBinding.LOGGER.error("Voxy cache {} failed for {}", request.action, request.entry.path(), error);
                client.execute(() -> notifyUser("failed"));
            }
            finally
            {
                busy = null;
            }
        });
    }

    // A fast reconnect must not open a database while the migration holds its lock.
    public static boolean blockReopen()
    {
        Path working = busy;
        if (working == null || !working.equals(WorldBindingStore.getSingleplayerWorldRoot())) return false;
        notifyUser("rejoin");
        return true;
    }

    private static final class Picker extends Screen
    {
        private final Screen parent;
        private final Path world;
        private final Path opened;
        private final Operation action;
        private List<Entry> entries;
        private Component status = text("scanning");
        private List<FormattedCharSequence> statusLines;
        private int titleY;

        Picker(Screen parent, Path world, Path opened, Operation action)
        {
            super(Component.translatable("halfmasa.config.extensions.name." +
                    (action == Operation.DELETE ? "voxyDeleteCache" : "voxyMoveCache")));
            this.parent = parent;
            this.world = world;
            this.opened = opened;
            this.action = action;
        }

        private void scan(Path game)
        {
            Thread.ofVirtual().name("HalfMasa Voxy scan").start(() -> {
                try
                {
                    List<Entry> snapshot = VoxyCacheFiles.scan(game, this.world, this.opened);
                    this.minecraft.execute(() -> {
                        if (this.minecraft.gui.screen() != this) return;
                        this.entries = snapshot;
                        this.status = text(this.action == Operation.DELETE ? "delete_hint" : "copy_hint");
                        this.rebuildWidgets();
                    });
                }
                catch (IOException | RuntimeException error)
                {
                    XaeroWorldBinding.LOGGER.warn("Cannot scan Voxy caches for {}", this.world, error);
                    this.minecraft.execute(() -> {
                        if (this.minecraft.gui.screen() != this) return;
                        this.status = text("failed");
                        this.rebuildWidgets();
                    });
                }
            });
        }

        private static String size(Entry entry)
        {
            return String.format(Locale.ROOT, "%.2f MiB", entry.bytes() / 1048576.0);
        }

        @Override
        protected void init()
        {
            int w = Math.min(360, this.width - 24);
            int center = this.width / 2;
            this.statusLines = this.font.split(this.status, w);
            int headingHeight = this.font.lineHeight * (1 + this.statusLines.size()) + 12;
            int rows = 2 * VoxyPaths.Format.values().length + 1; // Two locations per format, then Back.
            int pitch = Math.clamp((this.height - headingHeight - 12) / rows, this.font.lineHeight + 4, 24);
            int buttonHeight = Math.min(20, pitch - 2);
            this.titleY = Math.max(2, (this.height - headingHeight - rows * pitch) / 2);
            int y = this.titleY + headingHeight;
            if (this.entries != null)
            {
                for (Entry entry : this.entries)
                {
                    boolean allowed = this.action == Operation.COPY ? entry.canCopy() : entry.canDelete();
                    Component state = !entry.exists() ? text("empty") : !entry.recognized() || entry.bytes() < 0 ?
                            text("unknown") : allowed ? Component.literal(size(entry)) :
                            text(this.action == Operation.COPY ? "occupied" : "in_use");
                    Component label = text("row", text(entry.external() ? "external" : "local"),
                            text(entry.surface() ? "surface" : entry.compact() ? "compact" : "native"), state);
                    Component detail = this.action == Operation.COPY
                            ? text("route", entry.path().toString(), entry.target().toString())
                            : Component.literal(entry.path().toString());
                    Button button = this.addRenderableWidget(Button.builder(label, b -> confirm(entry))
                            .bounds(center - w / 2, y, w, buttonHeight).tooltip(Tooltip.create(detail)).build());
                    button.active = allowed;
                    y += pitch;
                }
            }
            this.addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> this.onClose())
                    .bounds(center - 75, this.titleY + headingHeight + (rows - 1) * pitch + 2, 150, buttonHeight).build());
        }

        private void confirm(Entry entry)
        {
            boolean delete = this.action == Operation.DELETE;
            Component details = text(delete ? "confirm_delete" : "confirm_copy", this.world.getFileName().toString(),
                    size(entry), entry.path().toString(), entry.target().toString());
            ConfirmScreen dialog = new ConfirmScreen(confirmed -> {
                if (!confirmed)
                {
                    this.minecraft.gui.setScreen(this);
                    return;
                }
                if (pending == null && busy == null && this.world.equals(WorldBindingStore.getSingleplayerWorldRoot())
                        && this.opened.equals(active))
                {
                    pending = new Request(this.world, this.opened, this.action, entry);
                    notifyUser("queued");
                }
                else notifyUser("changed");
                this.onClose();
            }, this.title, details, text(delete ? "delete" : "copy"), CommonComponents.GUI_CANCEL);
            this.minecraft.gui.setScreen(dialog);
            if (delete) dialog.setDelay(10);
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta)
        {
            super.extractRenderState(graphics, mouseX, mouseY, delta);
            graphics.centeredText(this.font, this.title, this.width / 2, this.titleY, 0xFFFFFFFF);
            int y = this.titleY + this.font.lineHeight + 4;
            for (FormattedCharSequence line : this.statusLines)
            {
                graphics.centeredText(this.font, line, this.width / 2, y, 0xFFBBBBBB);
                y += this.font.lineHeight;
            }
        }

        @Override
        public void onClose()
        {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}
//#endif
