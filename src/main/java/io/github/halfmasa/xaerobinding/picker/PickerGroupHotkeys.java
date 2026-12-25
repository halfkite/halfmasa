package io.github.halfmasa.xaerobinding.picker;

import com.google.gson.JsonParseException;
import fi.dy.masa.malilib.config.IConfigStringList;
import fi.dy.masa.malilib.config.options.ConfigHotkey;
import fi.dy.masa.malilib.event.InputEventHandler;
import io.github.halfmasa.xaerobinding.XaeroWorldBinding;
import io.github.halfmasa.xaerobinding.config.Configs;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class PickerGroupHotkeys {
    public static final String CATEGORY = "halfmasa.hotkeys.picker_groups";
    private static List<ConfigHotkey> keys = List.of();
    public static List<ConfigHotkey> keys() { return keys; }

    public static void reload() {
        List<ConfigHotkey> next = new ArrayList<>();
        var dir = PickerGroups.directory();
        if (PickerGroups.enabled() && Files.isDirectory(dir)) {
            try (var paths = Files.newDirectoryStream(dir, "*.json")) {
                for (var path : paths) {
                    String file = path.getFileName().toString();
                    int split = file.indexOf('.');
                    if (split <= 0 || split >= file.length() - 6) continue;
                    String mod = file.substring(0, split);
                    String name = file.substring(split + 1, file.length() - 5);
                    if (!FabricLoader.getInstance().isModLoaded(mod)) continue;
                    try {
                        for (var group : PickerGroups.read(path)) {
                            if (group.key.isBlank()) continue;
                            ConfigHotkey key = new ConfigHotkey(mod + "." + name + " / " + group.name, "");
                            //#if MC >= 1.21.11
                            key.setHotkeyStringValue(group.key);
                            //#else
                            //$$ key.setValueFromString(group.key);
                            //#endif
                            String groupName = group.name;
                            key.getKeybind().setCallback((action, binding) -> {
                                if (!PickerGroups.enabled()) return false;
                                // Reloading configs can rebuild the key map. Finish dispatch first.
                                //#if MC >= 1.21.3
                                Minecraft.getInstance().schedule(() -> toggle(mod, name, groupName));
                                //#else
                                //$$ Minecraft.getInstance().tell(() -> toggle(mod, name, groupName));
                                //#endif
                                return true;
                            });
                            next.add(key);
                        }
                    } catch (IOException | JsonParseException error) {
                        XaeroWorldBinding.LOGGER.error("Cannot read picker groups {}", path, error);
                    }
                }
            } catch (IOException error) {
                XaeroWorldBinding.LOGGER.error("Cannot list picker groups", error);
            }
        }
        keys = List.copyOf(next);
        var manager = InputEventHandler.getKeybindManager();
        manager.addHotkeysForCategory(XaeroWorldBinding.MOD_NAME, CATEGORY, keys);
        manager.updateUsedKeys();
    }

    // Resolve on first use after launch. Do not initialize optional mods during config loading.
    private static IConfigStringList resolve(String mod, String name) throws ReflectiveOperationException {
        Class<?> root = switch (mod) {
            case "halfmasa" -> Configs.class;
            case "tweakeroo" -> Class.forName("fi.dy.masa.tweakeroo.config.Configs$Lists");
            case "litematica-printer" -> Class.forName("me.aleksilassila.litematica.printer.config.Configs");
            default -> null;
        };
        if (root == null) return null;
        List<Class<?>> containers = new ArrayList<>();
        containers.add(root);
        if (mod.equals("litematica-printer")) Collections.addAll(containers, root.getClasses());
        for (Class<?> type : containers) {
            for (var field : type.getFields()) {
                if (Modifier.isStatic(field.getModifiers()) && IConfigStringList.class.isAssignableFrom(field.getType())
                        && field.get(null) instanceof IConfigStringList list && name.equals(list.getName())
                        && PickerGroups.supports(mod, list)) return list;
            }
        }
        return null;
    }

    static Component statusMessage(IConfigStringList owner, String groupName, boolean enabled) {
        var state = Component.translatable(enabled ? "halfmasa.picker.group.enabled" : "halfmasa.picker.group.disabled")
                .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED);
        return Component.translatable("halfmasa.picker.group.status", owner.getConfigGuiDisplayName(), groupName, state);
    }

    static boolean toggle(String mod, String name, String groupName) {
        if (!PickerGroups.enabled()) return false;
        try {
            var owner = resolve(mod, name);
            if (owner == null) return false;
            var draft = new PickerGroups(mod, owner);
            for (var g : draft.groups) {
                if (!g.name.equals(groupName)) continue;
                g.on = !g.on;
                if (!draft.save()) return false;
                var player = Minecraft.getInstance().player;
                if (player != null) io.github.halfmasa.xaerobinding.compat.MinecraftClientCompat.setOverlayMessage(
                        Minecraft.getInstance(), statusMessage(owner, g.name, g.on), false);
                return true;
            }
        } catch (ReflectiveOperationException | IOException | JsonParseException e) {
            XaeroWorldBinding.LOGGER.error("Cannot toggle picker group {}.{}", mod, name, e);
        }
        return false;
    }
}
