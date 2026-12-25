package io.github.halfmasa.xaerobinding.picker;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import fi.dy.masa.malilib.config.IConfigStringList;
import fi.dy.masa.malilib.config.options.ConfigStringList;
import io.github.halfmasa.xaerobinding.config.Configs;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.slf4j.LoggerFactory;

/** Editor-only copy. The owning mod always sees an ordinary list of enabled IDs. */
public final class PickerEditList extends ConfigStringList {
    private record Disabled(int index, String value) {}
    private static final Gson JSON = new Gson();
    private final IConfigStringList owner;
    private final Path file;
    private final List<Boolean> enabled = new ArrayList<>();
    private boolean changed;

    private PickerEditList(IConfigStringList owner, Path file) throws IOException {
        super(owner.getName(), owner.getDefaultStrings());
        this.owner = owner;
        this.file = file;
        setStrings(owner.getStrings());
        enabled.addAll(Collections.nCopies(getStrings().size(), true));
        if (Files.notExists(file)) return;
        Disabled[] saved = JSON.fromJson(Files.readString(file), Disabled[].class);
        if (saved == null) throw new JsonParseException("Missing disabled entries");
        int previous = -1;
        for (Disabled row : saved) {
            if (row == null || row.value == null || row.index <= previous)
                throw new JsonParseException("Invalid disabled entry");
            previous = row.index;
            // The user may have shortened the active list in another editor.
            int index = Math.min(row.index, enabled.size());
            getStrings().add(index, row.value);
            enabled.add(index, false);
        }
    }

    public static IConfigStringList open(String mod, IConfigStringList owner) {
        if (owner instanceof PickerEditList || !PickerPolicy.enabled()
                || !Configs.REGISTRY_PICKER_ENTRY_TOGGLE.getBooleanValue()
                || PickerPolicy.kinds(mod, owner).isEmpty()) return owner;
        Path file = disabledFile(mod, owner);
        try {
            return new PickerEditList(owner, file);
        } catch (IOException | JsonParseException e) {
            LoggerFactory.getLogger(PickerEditList.class).error("Cannot load disabled entries from {}", file, e);
            return owner;
        }
    }

    private static Path disabledFile(String mod, IConfigStringList owner) {
        return Configs.getHalfMasaDirectory().resolve("picker-disabled")
                .resolve(mod + "." + owner.getName() + ".json");
    }

    static PickerEditList forGroups(String mod, IConfigStringList owner) throws IOException {
        return new PickerEditList(owner, disabledFile(mod, owner));
    }

    boolean enabled(int index) { return enabled.get(index); }
    void replaceRows(List<String> values, List<Boolean> flags) {
        setStrings(values);
        enabled.clear();
        enabled.addAll(flags);
    }
    public boolean changed() { return changed; }

    void toggle(int index) {
        enabled.set(index, !enabled(index));
        changed = true;
    }

    void insert(int index) {
        getStrings().add(index, "");
        enabled.add(index, true);
        changed = true;
    }

    void remove(int index) {
        getStrings().remove(index);
        enabled.remove(index);
        changed = true;
    }

    void move(int index, int target) {
        Collections.swap(getStrings(), index, target);
        Collections.swap(enabled, index, target);
        changed = true;
    }

    public boolean commit() {
        var active = new ArrayList<String>();
        var disabled = new ArrayList<Disabled>();
        for (int i = 0; i < getStrings().size(); i++) {
            String value = getStrings().get(i);
            if (enabled(i)) active.add(value);
            else disabled.add(new Disabled(i, value));
        }
        try {
            if (disabled.isEmpty()) {
                Files.deleteIfExists(file);
            } else {
                Files.createDirectories(file.getParent());
                Path temp = file.resolveSibling(file.getFileName() + ".tmp");
                Files.writeString(temp, JSON.toJson(disabled));
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            }
        } catch (IOException e) {
            LoggerFactory.getLogger(PickerEditList.class).error("Could not save {}. Keeping original list.", file, e);
            return false;
        }
        owner.setStrings(active);
        changed = false;
        return true;
    }
}
