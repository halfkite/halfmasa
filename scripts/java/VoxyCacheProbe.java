package io.github.halfmasa.voxysmoke;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyCacheActions;
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyCacheFiles.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** Drive the real trigger and confirmation screens in a disposable run_voxy_smoke.py world. */
public final class VoxyCacheProbe {
    private static Path local, external;
    private static int stage;
    private static int attempt;

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError("VOXY_SMOKE cache stage " + stage + ": " + description);
    }

    private static Object field(Object instance, String name) throws ReflectiveOperationException {
        var field = (instance == null ? VoxyCacheActions.class : instance.getClass()).getDeclaredField(name);
        field.setAccessible(true);
        return field.get(instance);
    }

    private static void checkScope(Minecraft mc, boolean rejoined) throws IOException, ReflectiveOperationException {
        Path game = mc.gameDirectory.toPath().toAbsolutePath().normalize();
        check(game.endsWith("game") && game.getParent().getParent().endsWith("build/voxy-smoke")
                && game.getParent().getFileName().toString().matches("[0-9]{8}-[0-9]{6}-[0-9]{6}")
                && Files.isRegularFile(game.getParent().resolve("voxy-test.jar")), "not a smoke test directory");
        Path world = game.resolve("saves/voxy-smoke");
        check(mc.getSingleplayerServer() != null && mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT)
                .toAbsolutePath().normalize().equals(world) && world.equals(world.toRealPath()), "unexpected world");
        UUID id = UUID.fromString(Files.readString(world.resolve("config/halfmasa/voxy-world-id")).strip());
        Path expected = game.resolve(".voxy/saves/singleplayer/compact-v1").resolve(id.toString());
        check(expected.equals(field(null, "active")) && expected.equals(expected.toRealPath()), "wrong active path");
        if (!rejoined) {
            external = expected;
            local = world.resolve("voxy-halfmasa-compact-v1");
            check(Files.notExists(local), "test destination already exists");
        } else {
            check(expected.equals(external) && local.equals(world.resolve("voxy-halfmasa-compact-v1"))
                    && local.equals(local.toRealPath()), "delete outside copied test directory");
        }
        check(field(null, "pending") == null && field(null, "busy") == null, "existing operation");
    }

    private static List<Button> buttons(Screen screen) {
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();
    }

    private static boolean click(Button button) {
        var event = new MouseButtonEvent(button.getX() + button.getWidth() / 2.0,
                button.getY() + button.getHeight() / 2.0, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        return button.mouseClicked(event, false);
    }

    // Attempt 0 cancels the confirmation, 1 cancels the queued operation, 2 commits on disconnect.
    public static boolean step(Minecraft mc, boolean rejoined) throws IOException, ReflectiveOperationException {
        var action = rejoined ? Configs.VOXY_DELETE_CACHE : Configs.VOXY_MOVE_CACHE;
        switch (stage) {
            case 0 -> {
                checkScope(mc, rejoined);
                check(action.trigger(), "trigger did not open picker");
                stage = 1;
            }
            case 1 -> {
                Screen picker = mc.gui.screen();
                check(picker != null && picker.getClass().getName().equals(VoxyCacheActions.class.getName() + "$Picker"),
                        "wrong picker");
                if (!(field(picker, "entries") instanceof List<?> entries)) return false;
                var rows = buttons(picker);
                check(entries.size() == 6 && rows.size() == 7, "expected six cache choices and Back");
                int lastBottom = 0;
                for (Button row : rows) {
                    check(row.getY() >= lastBottom && row.getY() + row.getHeight() <= picker.height,
                            "cache buttons overlap or extend below the screen");
                    lastBottom = row.getY() + row.getHeight();
                }
                Button selected = null;
                boolean sawActive = false;
                for (int i = 0; i < entries.size(); i++) {
                    Entry entry = (Entry) entries.get(i);
                    Button row = rows.get(i);
                    check(entry.surface() == (i >= 4) && !row.getMessage().getString().contains("halfmasa.voxy.cache."),
                            "missing surface cache option or translation");
                    check(row.active == (rejoined ? entry.canDelete() : entry.canCopy()), "button eligibility");
                    if (entry.active()) {
                        sawActive = true;
                        check(entry.path().equals(external), "active row mismatch");
                        if (rejoined) check(!row.active && !click(row) && mc.gui.screen() == picker, "active delete");
                    }
                    if (entry.path().equals(rejoined ? local : external)) {
                        check(entry.compact() && entry.target().equals(rejoined ? external : local)
                                && entry.bytes() > 0 && row.active, "unexpected operation scope");
                        selected = row;
                    }
                }
                check(sawActive && selected != null && click(selected), "select cache");
                check(mc.gui.screen() instanceof ConfirmScreen, "confirmation missing");
                if (rejoined) {
                    var yes = buttons(mc.gui.screen()).getFirst();
                    check(!yes.active && !click(yes) && field(null, "pending") == null, "delete delay bypassed");
                }
                stage = 2;
            }
            case 2 -> {
                check(mc.gui.screen() instanceof ConfirmScreen, "confirmation lost");
                var dialog = buttons(mc.gui.screen());
                check(dialog.size() == 2, "confirmation actions");
                if (!dialog.getFirst().active) return false;
                check(click(dialog.get(attempt == 0 ? 1 : 0)), "confirmation click");
                check(Files.exists(local) == rejoined && Files.isDirectory(external), "modified before disconnect");
                if (attempt == 0) {
                    check(field(null, "pending") == null, "cancel still queued");
                    attempt++;
                    stage = 1;
                } else {
                    check(field(null, "pending") != null, "operation not queued");
                    if (attempt == 2) {
                        System.out.println("VOXY_SMOKE CACHE_QUEUED " + (rejoined ? "DELETE" : "COPY"));
                        stage = 4;
                        return true;
                    }
                    check(action.trigger() && mc.gui.screen() instanceof ConfirmScreen, "cancel queued request");
                    stage = 3;
                }
            }
            case 3 -> {
                check(click(buttons(mc.gui.screen()).getFirst()) && field(null, "pending") == null,
                        "queued operation not cancelled");
                check(Files.exists(local) == rejoined && Files.isDirectory(external), "queued cancellation modified files");
                attempt++;
                stage = 0;
            }
            default -> throw new AssertionError("Expected disconnect");
        }
        return false;
    }

    public static boolean finished(Minecraft mc, boolean rejoined) throws IOException, ReflectiveOperationException {
        check(stage == 4 && mc.gui.screen() instanceof TitleScreen, "expected title screen");
        if (field(null, "busy") != null) return false;
        check(field(null, "pending") == null && field(null, "active") == null, "session still active");
        check(Files.isRegularFile(external.resolve("config.json"))
                && Files.isRegularFile(local.getParent().resolve("level.dat")), "lost source or world");
        if (rejoined) {
            check(Files.notExists(local), "residual copy remains");
        } else {
            int databases = 0;
            try (var stream = Files.walk(external)) {
                for (Path file : stream.filter(Files::isRegularFile).toList()) {
                    Path target = local.resolve(external.relativize(file));
                    check(Files.isRegularFile(target) && !Files.isSameFile(file, target)
                            && Files.mismatch(file, target) == -1, "different or missing copy: " + file);
                    if (file.endsWith("CURRENT")) databases++;
                }
            }
            check(databases > 0, "missing RocksDB files");
        }
        System.out.println("VOXY_SMOKE CACHE_PASS " + (rejoined ? "DELETE" : "COPY"));
        stage = attempt = 0;
        return true;
    }
}
