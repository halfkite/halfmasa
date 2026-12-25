package io.github.halfmasa.xaerobinding.picker;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import fi.dy.masa.malilib.config.ConfigManager;
import fi.dy.masa.malilib.config.IConfigStringList;
import io.github.halfmasa.xaerobinding.config.Configs;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import org.slf4j.LoggerFactory;

/** The existing active/disabled lists remain authoritative, even after editing without groups. */
final class PickerGroups {
    private static final Gson JSON = new Gson();
    static final class Row {
        String value;
        boolean on;
        Row(String value, boolean on) { this.value = value; this.on = on; }
    }
    static final class Group {
        String name;
        String key = "";
        String preset;
        boolean includesLiquidDefaults;
        boolean on = true;
        boolean open = true;
        final List<Row> rows = new ArrayList<>();
        Group(String name) { this.name = name; }
    }

    final String mod;
    final IConfigStringList owner;
    final List<Group> groups = new ArrayList<>();
    final Group loose = new Group("");
    private final Path path;
    private final PickerEditList flat;
    private final List<String> original;
    private record Slot(String value, boolean active) {}
    private record Membership(Group group, Row row) {}

    static Path directory() { return Configs.getHalfMasaDirectory().resolve("picker-groups"); }
    static boolean enabled() { return PickerPolicy.enabled() && Configs.REGISTRY_PICKER_GROUPS.getBooleanValue(); }

    static boolean supports(String mod, IConfigStringList list) {
        String name = list.getName().toLowerCase(Locale.ROOT);
        return (name.endsWith("blacklist") || name.endsWith("whitelist"))
                && !PickerPolicy.kinds(mod, list).isEmpty();
    }

    static Group[] read(Path path) throws IOException {
        Group[] data = JSON.fromJson(Files.readString(path), Group[].class);
        if (data == null) throw new JsonParseException("Missing groups");
        Set<String> names = new HashSet<>();
        for (Group g : data) {
            if (g == null || g.name == null || g.name.isBlank() || !names.add(g.name) ||
                    g.key == null || g.rows == null || g.rows.stream().anyMatch(r -> r == null || r.value == null))
                throw new JsonParseException("Invalid group");
        }
        return data;
    }

    PickerGroups(String mod, IConfigStringList owner) throws IOException {
        this.mod = mod;
        this.owner = owner;
        original = List.copyOf(owner.getStrings());
        flat = PickerEditList.forGroups(mod, owner);
        path = directory().resolve(mod + "." + owner.getName() + ".json");
        Map<Slot, Deque<Membership>> slots = new HashMap<>();
        if (!Files.notExists(path)) {
            for (Group g : read(path)) {
                groups.add(g);
                for (Row r : g.rows) {
                    slots.computeIfAbsent(new Slot(r.value, g.on && r.on), k -> new ArrayDeque<>())
                            .addLast(new Membership(g, r));
                }
                g.rows.clear();
            }
        }
        // A queue per value preserves repeated IDs. New external entries have no group.
        for (int i = 0; i < flat.getStrings().size(); i++) {
            Slot slot = new Slot(flat.getStrings().get(i), flat.enabled(i));
            var matches = slots.get(slot);
            if (matches == null || matches.isEmpty()) loose.rows.add(new Row(slot.value, slot.active));
            else {
                var match = matches.removeFirst();
                match.group.rows.add(match.row);
            }
        }
        // Upgrade old whitelist presets once, preserving later edits and switches.
        if (owner == Configs.BLOCK_RENDER_WHITELIST) {
            for (Group group : groups) {
                if (!"ores".equals(group.preset) || group.includesLiquidDefaults) continue;
                for (String id : BlockRenderPresets.LIQUIDS) {
                    if (group.rows.stream().noneMatch(row -> id.equals(row.value)))
                        group.rows.add(new Row(id, true));
                }
                group.includesLiquidDefaults = true;
            }
        }
        groups.add(loose);
    }

    boolean save() {
        if (!owner.getStrings().equals(original)) return false;
        List<String> values = new ArrayList<>();
        List<Boolean> flags = new ArrayList<>();
        for (Group group : groups) {
            for (Row row : group.rows) {
                values.add(row.value);
                flags.add(group.on && row.on);
            }
        }
        flat.replaceRows(values, flags);
        try {
            Files.createDirectories(directory());
            String previous = Files.notExists(path) ? null : Files.readString(path);
            writeMetadata(JSON.toJson(groups.stream().filter(g -> g != loose).toList()));
            if (!flat.commit()) {
                if (previous == null) Files.deleteIfExists(path);
                else writeMetadata(previous);
                return false;
            }
        } catch (IOException e) {
            LoggerFactory.getLogger(PickerGroups.class).error("Cannot save groups {}", path, e);
            return false;
        }
        ConfigManager.getInstance().onConfigsChanged(mod);
        return true;
    }

    private void writeMetadata(String content) throws IOException {
        Path temp = Files.createTempFile(directory(), "groups-", ".tmp");
        try {
            Files.writeString(temp, content);
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
