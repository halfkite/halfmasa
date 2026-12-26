package io.github.halfmasa.voxysmoke;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.config.VoxyPredictQuality;
import io.github.halfmasa.xaerobinding.feature.voxy.ui.VoxyNumberScreen;
import net.caffeinemc.mods.sodium.client.config.ConfigManager;
import net.caffeinemc.mods.sodium.client.config.structure.BooleanOption;
import net.caffeinemc.mods.sodium.client.config.structure.EnumOption;
import net.caffeinemc.mods.sodium.client.config.structure.ExternalButtonOption;
import net.caffeinemc.mods.sodium.client.config.structure.IntegerOption;
import net.caffeinemc.mods.sodium.client.config.structure.OptionPage;
import net.caffeinemc.mods.sodium.client.gui.ColorTheme;
import net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen;
import net.caffeinemc.mods.sodium.client.gui.options.control.AbstractOptionList;
import net.caffeinemc.mods.sodium.client.util.Dim2i;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.resources.Identifier;

import java.util.List;

/** In-game probe for run_voxy_smoke.py --options. Never confirm a cache operation here. */
public final class VoxyOptionsProbe {
    private static final boolean REESE = FabricLoader.getInstance().isModLoaded("reeses-sodium-options");
    private static final KeyEvent ENTER = new KeyEvent(InputConstants.KEY_RETURN, InputConstants.KEYCODE_RETURN, 0);

    public static void run(Minecraft mc) {
        var previous = mc.gui.screen();
        var config = ConfigManager.CONFIG;
        check(config != null, "Sodium config unavailable");
        config.resetAllOptionsFromBindings();
        var external = option("halfmasa:voxy_external_storage", BooleanOption.class);
        var compact = option("halfmasa:voxy_compact_storage", BooleanOption.class);
        var surface = option("halfmasa:voxy_surface_only", BooleanOption.class);
        var perimeters = option("halfmasa:voxy_protect_perimeters", BooleanOption.class);
        var depth = option("halfmasa:voxy_cave_depth", IntegerOption.class);
        var builds = option("halfmasa:voxy_protect_builds", BooleanOption.class);
        var numeric = option("halfmasa:voxy_numeric_input", BooleanOption.class);
        var distance = option("voxy:render_distance", IntegerOption.class);
        boolean oldExternal = Configs.VOXY_EXTERNAL_STORAGE.getBooleanValue();
        boolean oldCompact = Configs.VOXY_COMPACT_STORAGE.getBooleanValue();
        boolean oldSurface = Configs.VOXY_SURFACE_ONLY.getBooleanValue();
        boolean oldPerimeters = Configs.VOXY_PROTECT_PERIMETERS.getBooleanValue();
        int oldDepth = Configs.VOXY_CAVE_DEPTH.getIntegerValue();
        boolean oldBuilds = Configs.VOXY_PROTECT_BUILDS.getBooleanValue();
        boolean oldNumeric = Configs.VOXY_NUMERIC_INPUT.getBooleanValue();
        int oldDistance = distance.getValidatedValue();
        try {
            mc.gui.setScreen(VideoSettingsScreen.createScreen(previous));
            // Reese replaces Sodium's screen during init.
            var parent = mc.gui.screen();
            check(parent != null && (REESE ? parent.getClass().getSimpleName().equals("SodiumVideoOptionsScreen")
                    : parent instanceof VideoSettingsScreen), "video screen");
            checkGroup();
            checkPrediction(mc, parent, numeric);
            var threads = option("voxy:thread_count", IntegerOption.class);
            var move = option("halfmasa:voxy_move_cache", ExternalButtonOption.class);
            var delete = option("halfmasa:voxy_delete_cache", ExternalButtonOption.class);
            check(config.getModOptions().stream().flatMap(mod -> mod.pages().stream())
                    .anyMatch(page -> page instanceof OptionPage options
                            && options.groups().stream().anyMatch(group -> group.options().contains(threads))
                            && options.groups().stream().anyMatch(group -> group.options().containsAll(
                                    List.of(external, compact, surface, perimeters, depth, builds, numeric, move, delete)))),
                    "HalfMasa group missing from Voxy page");
            check(!oldSurface && oldPerimeters && oldDepth == 16 && oldBuilds, "surface defaults");
            check(surface.isEnabled() && !perimeters.isEnabled() && !depth.isEnabled() && !builds.isEnabled(),
                    "surface controls should follow staged values");
            for (var button : List.of(move, delete)) {
                String id = button.getName().getString();
                button.getCurrentScreenConsumer().accept(parent);
                var picker = mc.gui.screen();
                check(picker != null && picker != parent && picker.getTitle().getString().equals(id), id);
                picker.onClose();
                check(mc.gui.screen() == parent, id + " back");
            }

            external.modifyValue(!oldExternal);
            compact.modifyValue(!oldCompact);
            check(!surface.isEnabled() && !depth.isEnabled(), "surface requires compact storage");
            numeric.modifyValue(!oldNumeric);
            check(Configs.VOXY_EXTERNAL_STORAGE.getBooleanValue() == oldExternal
                    && Configs.VOXY_COMPACT_STORAGE.getBooleanValue() == oldCompact
                    && Configs.VOXY_NUMERIC_INPUT.getBooleanValue() == oldNumeric, "premature toggle write");
            config.resetAllOptionsFromBindings();
            check(external.getValidatedValue() == oldExternal && compact.getValidatedValue() == oldCompact
                    && numeric.getValidatedValue() == oldNumeric, "undo toggles");

            numeric.modifyValue(false);
            click(parent, distance, false);
            check(mc.gui.screen() == parent && distance.getValidatedValue() == oldDistance, "disabled input");
            numeric.modifyValue(true);
            surface.modifyValue(true);
            check(perimeters.isEnabled() && depth.isEnabled() && builds.isEnabled(), "enabled surface controls");
            check(depth.getSteppedValidator().min() == 0 && depth.getSteppedValidator().max() == 64,
                    "cave entrance bounds");
            var depthEdit = open(mc, parent, depth);
            depthEdit.setValue("65");
            mc.gui.screen().keyPressed(ENTER);
            check(mc.gui.screen() instanceof VoxyNumberScreen && depth.getValidatedValue() == oldDepth,
                    "accepted out-of-bounds cave depth");
            for (int limit : List.of(0, 64)) {
                depthEdit.setValue(Integer.toString(limit));
                mc.gui.screen().keyPressed(ENTER);
                check(mc.gui.screen() == parent && depth.getValidatedValue() == limit, "cave depth " + limit);
                if (limit == 0) depthEdit = open(mc, parent, depth);
            }
            perimeters.modifyValue(false);
            builds.modifyValue(false);
            check(Configs.VOXY_SURFACE_ONLY.getBooleanValue() == oldSurface
                    && Configs.VOXY_PROTECT_PERIMETERS.getBooleanValue() == oldPerimeters
                    && Configs.VOXY_CAVE_DEPTH.getIntegerValue() == oldDepth
                    && Configs.VOXY_PROTECT_BUILDS.getBooleanValue() == oldBuilds, "premature surface write");
            config.applyAllOptions();
            config.resetAllOptionsFromBindings();
            check(Configs.VOXY_SURFACE_ONLY.getBooleanValue() && !Configs.VOXY_PROTECT_PERIMETERS.getBooleanValue()
                    && Configs.VOXY_CAVE_DEPTH.getIntegerValue() == 64 && !Configs.VOXY_PROTECT_BUILDS.getBooleanValue()
                    && depth.getValidatedValue() == 64, "surface apply and reload");
            click(parent, distance, true);
            check(mc.gui.screen() == parent, "slider track opened editor");
            distance.modifyValue(oldDistance);
            var edit = open(mc, parent, distance);
            for (String invalid : List.of("", "-1", "abc", "513", "999999999999")) {
                edit.setValue(invalid);
                mc.gui.screen().keyPressed(ENTER);
                check(mc.gui.screen() instanceof VoxyNumberScreen && distance.getValidatedValue() == oldDistance,
                        "accepted invalid distance " + invalid);
            }
            edit.setValue("512");
            mc.gui.screen().onClose();
            check(mc.gui.screen() == parent && distance.getValidatedValue() == oldDistance, "cancel input");
            int target = oldDistance == 256 ? 128 : 256;
            open(mc, parent, distance).setValue(Integer.toString(2 * target));
            mc.gui.screen().keyPressed(ENTER);
            check(mc.gui.screen() == parent && distance.getValidatedValue() == target, "chunk conversion");
            for (String id : List.of("voxy:thread_count", "voxy:subdivsize")) {
                var slider = option(id, IntegerOption.class);
                int step = slider.getSteppedValidator().max();
                open(mc, parent, slider).setValue(slider.formatValue(step).getString());
                mc.gui.screen().keyPressed(ENTER);
                check(mc.gui.screen() == parent && slider.getValidatedValue() == step, id);
            }
            check(distance.getValidatedValue() == target && numeric.getValidatedValue(), "lost pending changes");
            config.resetAllOptionsFromBindings();
            check(distance.getValidatedValue() == oldDistance, "undo distance");
            external.modifyValue(!oldExternal);
            compact.modifyValue(!oldCompact);
            numeric.modifyValue(!oldNumeric);
            distance.modifyValue(target);
            config.applyAllOptions();
            config.resetAllOptionsFromBindings();
            check(Configs.VOXY_EXTERNAL_STORAGE.getBooleanValue() != oldExternal
                    && Configs.VOXY_COMPACT_STORAGE.getBooleanValue() != oldCompact
                    && Configs.VOXY_NUMERIC_INPUT.getBooleanValue() != oldNumeric
                    && distance.getValidatedValue() == target, "apply and reload");
            if (!oldNumeric) checkSubdivision();
        } catch (ReflectiveOperationException problem) {
            throw new AssertionError("Voxy slider fixture", problem);
        } finally {
            config.resetAllOptionsFromBindings();
            external.modifyValue(oldExternal);
            compact.modifyValue(oldCompact);
            surface.modifyValue(oldSurface);
            perimeters.modifyValue(oldPerimeters);
            depth.modifyValue(oldDepth);
            builds.modifyValue(oldBuilds);
            numeric.modifyValue(oldNumeric);
            distance.modifyValue(oldDistance);
            config.applyAllOptions();
            mc.gui.setScreen(previous);
        }
        System.out.println("VOXY_SMOKE OPTIONS PASS " + (REESE ? "Reese" : "Sodium"));
    }

    private static void checkSubdivision() throws ReflectiveOperationException {
        var menu = Class.forName("me.cortex.voxy.client.config.VoxyConfigMenu");
        var encode = menu.getDeclaredMethod("ln2subDiv", int.class);
        var decode = menu.getDeclaredMethod("subDiv2ln", float.class);
        encode.setAccessible(true);
        decode.setAccessible(true);
        var range = option("voxy:subdivsize", IntegerOption.class).getSteppedValidator();
        for (int step = range.min(); step <= range.max(); step += range.step()) {
            check((Integer) decode.invoke(null, encode.invoke(null, step)) == step, "subdivision step " + step);
        }
    }

    @SuppressWarnings("unchecked")
    private static void checkPrediction(Minecraft mc, Screen parent, BooleanOption numeric)
            throws ReflectiveOperationException {
        var config = ConfigManager.CONFIG;
        var enabled = option("halfmasa:voxy_prediction", BooleanOption.class);
        EnumOption<VoxyPredictQuality> quality = option("halfmasa:voxy_predict_quality", EnumOption.class);
        var bar = option("halfmasa:voxy_predict_bar", BooleanOption.class);
        var trees = option("halfmasa:voxy_predict_trees", BooleanOption.class);
        var density = option("halfmasa:voxy_predict_density", IntegerOption.class);
        var workers = option("halfmasa:voxy_predict_threads", IntegerOption.class);
        var progress = option("halfmasa:voxy_predict_progress", BooleanOption.class);
        var interval = option("halfmasa:voxy_predict_interval", IntegerOption.class);
        var throttle = option("halfmasa:voxy_predict_throttle", BooleanOption.class);
        var controls = List.of(quality, bar, trees, density, workers, progress, interval, throttle);
        var threads = option("voxy:thread_count", IntegerOption.class);
        check(config.getModOptions().stream().flatMap(mod -> mod.pages().stream())
                .anyMatch(page -> page instanceof OptionPage options
                        && options.groups().stream().anyMatch(group -> group.options().contains(threads))
                        && options.groups().stream().anyMatch(group -> group.options().contains(enabled)
                                && group.options().containsAll(controls))), "prediction controls missing from Voxy");
        check(enabled.getTooltip().getString().contains("/voxy predict help"), "prediction help tooltip");
        for (var control : controls) {
            check(!control.getTooltip().getString().contains("halfmasa.config."), "untranslated prediction tooltip");
            check(!control.isEnabled(), "enabled before prediction");
        }
        check(!enabled.getValidatedValue() && quality.getValidatedValue() == VoxyPredictQuality.BALANCED
                && Configs.voxyPredictStep() == 4 && workers.getValidatedValue() == 0 && progress.getValidatedValue()
                && bar.getValidatedValue() && trees.getValidatedValue() && density.getValidatedValue() == 100
                && interval.getValidatedValue() == 30 && throttle.getValidatedValue(), "prediction defaults");
        boolean oldNumeric = numeric.getValidatedValue();
        try {
            numeric.modifyValue(true);
            enabled.modifyValue(true);
            for (var control : controls) check(control.isEnabled(), "prediction dependency");
            progress.modifyValue(false);
            check(!interval.isEnabled() && workers.isEnabled() && bar.isEnabled(), "progress interval dependency");
            trees.modifyValue(false);
            check(!density.isEnabled() && bar.isEnabled(), "tree density dependency");
            trees.modifyValue(true);
            bar.modifyValue(false);
            open(mc, parent, density).setValue("150");
            mc.gui.screen().keyPressed(ENTER);
            progress.modifyValue(true);
            open(mc, parent, workers).setValue("6");
            mc.gui.screen().keyPressed(ENTER);
            var edit = open(mc, parent, interval);
            edit.setValue("0");
            mc.gui.screen().keyPressed(ENTER);
            check(mc.gui.screen() instanceof VoxyNumberScreen && interval.getValidatedValue() == 30,
                    "accepted invalid progress interval");
            edit.setValue("60");
            mc.gui.screen().keyPressed(ENTER);
            check(mc.gui.screen() == parent && workers.getValidatedValue() == 6
                    && interval.getValidatedValue() == 60, "prediction number editor");
            quality.modifyValue(VoxyPredictQuality.FINE);
            throttle.modifyValue(false);
            check(!Configs.VOXY_PREDICTION.getBooleanValue() && Configs.voxyPredictStep() == 4
                    && Configs.VOXY_PREDICT_THREADS.getIntegerValue() == 0, "premature prediction write");
            config.applyAllOptions();
            config.resetAllOptionsFromBindings();
            check(Configs.VOXY_PREDICTION.getBooleanValue() && Configs.voxyPredictStep() == 2
                    && !Configs.VOXY_PREDICT_BAR.getBooleanValue() && Configs.VOXY_PREDICT_DENSITY.getIntegerValue() == 150
                    && Configs.VOXY_PREDICT_THREADS.getIntegerValue() == 6
                    && Configs.VOXY_PREDICT_INTERVAL.getIntegerValue() == 60
                    && !Configs.VOXY_PREDICT_THROTTLE.getBooleanValue(), "prediction apply");
            Configs.setVoxyPredictStep(8);
            config.resetAllOptionsFromBindings();
            check(quality.getValidatedValue() == VoxyPredictQuality.FASTEST, "prediction quality reload");
        } finally {
            for (var control : controls) control.resetToDefault();
            enabled.resetToDefault();
            numeric.modifyValue(oldNumeric);
            config.applyAllOptions();
            config.resetAllOptionsFromBindings();
        }
        System.out.println("VOXY_SMOKE PREDICTION_OPTIONS PASS");
    }

    private static void checkGroup() {
        boolean previous = Configs.VOXY_EXPANDED.getBooleanValue();
        var children = List.of(Configs.VOXY_EXTERNAL_STORAGE, Configs.VOXY_COMPACT_STORAGE, Configs.VOXY_SURFACE_ONLY,
                Configs.VOXY_PROTECT_PERIMETERS, Configs.VOXY_CAVE_DEPTH, Configs.VOXY_PROTECT_BUILDS,
                Configs.VOXY_PREDICTION, Configs.VOXY_PREDICT_QUALITY, Configs.VOXY_PREDICT_THREADS,
                Configs.VOXY_PREDICT_BAR, Configs.VOXY_PREDICT_TREES, Configs.VOXY_PREDICT_DENSITY,
                Configs.VOXY_PREDICT_PROGRESS, Configs.VOXY_PREDICT_INTERVAL, Configs.VOXY_PREDICT_THROTTLE,
                Configs.VOXY_NUMERIC_INPUT, Configs.VOXY_MOVE_CACHE, Configs.VOXY_DELETE_CACHE);
        try {
            for (boolean expanded : new boolean[]{false, true}) {
                Configs.VOXY_EXPANDED.setBooleanValue(expanded);
                var view = Configs.getExtensionsView();
                check(view.contains(Configs.VOXY_GROUP), "missing group");
                for (Object child : children) check(view.contains(child) == expanded, "group expanded=" + expanded);
            }
        } finally {
            Configs.VOXY_EXPANDED.setBooleanValue(previous);
        }
    }

    private static <T> T option(String id, Class<T> type) {
        var option = ConfigManager.CONFIG.getOption(Identifier.parse(id));
        check(type.isInstance(option), "missing option " + id);
        return type.cast(option);
    }

    private static EditBox open(Minecraft mc, Screen parent, IntegerOption option) throws ReflectiveOperationException {
        click(parent, option, false);
        var screen = mc.gui.screen();
        check(screen instanceof VoxyNumberScreen, "open " + option.getName().getString());
        check(screen.getFocused() instanceof EditBox, "initial text focus");
        var edit = (EditBox) screen.getFocused();
        check(edit.getValue().equals(option.formatValue(option.getValidatedValue()).getString()), "initial text");
        return edit;
    }

    // Use each frontend's actual mouseClicked path. The list only supplies a fixed scroll offset.
    private static void click(Screen parent, IntegerOption option, boolean track) throws ReflectiveOperationException {
        GuiEventListener row;
        if (REESE) {
            String pkg = "me.flashyreese.mods.reeses_sodium_options.client.gui.";
            var bounds = Class.forName(pkg + "layout.LayoutBounds").getConstructor(int.class, int.class, int.class, int.class)
                    .newInstance(20, 20, 300, 20);
            var theme = Class.forName(pkg + "theme.GuiTheme").getConstructor(int.class, int.class, int.class,
                    int.class, int.class, int.class).newInstance(0, 0, 0, 0, 0, 0);
            var state = Class.forName(pkg + "state.OptionsScreenUiState").getConstructor().newInstance();
            var constructor = Class.forName(pkg + "frame.option.IntegerSliderOptionRow").getDeclaredConstructor(
                    bounds.getClass(), theme.getClass(), Class.forName(pkg + "state.OptionStateStore"), IntegerOption.class);
            constructor.setAccessible(true);
            row = (GuiEventListener) constructor.newInstance(bounds, theme, state, option);
        } else {
            var bounds = new Dim2i(20, 20, 300, 20);
            var list = new AbstractOptionList(bounds) {
                @Override public int getScrollAmount() { return 0; }
            };
            row = option.getControl().createElement(parent, list, bounds, new ColorTheme(0xFF123456));
        }
        int x = coordinate(row, "X");
        int y = coordinate(row, "Y");
        var left = new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0);
        var event = new MouseButtonEvent(x + (track ? 5 : -9), y + 5, left);
        row.mouseClicked(event, false);
        if (track) {
            int clicked = option.getValidatedValue();
            var drag = new MouseButtonEvent(event.x() + 30, event.y(), left);
            check(row.mouseDragged(drag, 30, 0) && option.getValidatedValue() > clicked, "slider drag");
            row.mouseReleased(drag);
        }
    }

    private static int coordinate(GuiEventListener row, String axis) throws ReflectiveOperationException {
        var method = row.getClass().getDeclaredMethod((REESE ? "slider" : "getSlider") + axis);
        method.setAccessible(true);
        return (Integer) method.invoke(row);
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError("Voxy options: " + message);
    }
}
