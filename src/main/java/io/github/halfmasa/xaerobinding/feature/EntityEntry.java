package io.github.halfmasa.xaerobinding.feature;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
//#if MC >= 1.21.11
import net.minecraft.resources.Identifier;
//#else
//$$ import net.minecraft.resources.ResourceLocation;
//#endif
//#if MC >= 1.21.8
import net.minecraft.util.ProblemReporter;
//#endif
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
//#if MC >= 1.21.8
import net.minecraft.world.level.storage.TagValueOutput;
//#endif

/** Client entity selectors. Only the identifier is case insensitive. */
//#if MC >= 1.21.11
public record EntityEntry(Identifier id, String suffix, CompoundTag condition) {
//#else
//$$ public record EntityEntry(ResourceLocation id, String suffix, CompoundTag condition) {
//#endif
    public static String base(String text) {
        int start = text.indexOf('{');
        return (start < 0 ? text : text.substring(0, start)).strip().toLowerCase(Locale.ROOT);
    }

    public static EntityEntry parse(String text) {
        if (text == null || text.isBlank()) return null;
        //#if MC >= 1.21.11
        Identifier id = Identifier.tryParse(base(text));
        //#else
        //$$ ResourceLocation id = ResourceLocation.tryParse(base(text));
        //#endif
        if (id == null) return null;
        int start = text.indexOf('{');
        if (start < 0) return new EntityEntry(id, "", null);
        String suffix = text.substring(start).stripTrailing();
        try {
            //#if MC >= 1.21.5
            CompoundTag condition = TagParser.parseCompoundFully(suffix);
            //#else
            //$$ CompoundTag condition = TagParser.parseTag(suffix);
            //#endif
            if (condition.isEmpty()) return new EntityEntry(id, "", null);
            return new EntityEntry(id, suffix, condition);
        } catch (CommandSyntaxException invalid) {
            return null; // A broken condition must never turn into a type-wide match.
        }
    }

    // Client-thread only. A snapshot has no back-reference to its weak entity key.
    private record Snapshot(UUID uuid, int tick, CompoundTag data) {}
    private static final Map<Entity, Snapshot> snapshots = new WeakHashMap<>();

    private static CompoundTag snapshot(Entity entity) {
        Snapshot previous = snapshots.get(entity);
        if (previous != null && previous.tick == entity.tickCount && previous.uuid.equals(entity.getUUID()))
            return previous.data;
        //#if MC >= 1.21.8
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        entity.saveWithoutId(output);
        CompoundTag data = output.buildResult();
        //#else
        //$$ CompoundTag data = entity.saveWithoutId(new CompoundTag());
        //#endif
        snapshots.put(entity, new Snapshot(entity.getUUID(), entity.tickCount, data));
        return data;
    }

    // Restrict quick picks to identifying traits. Position, health, timers and UUID change
    // independently of the variant or would limit the rule to one individual.
    private static final List<String> TRAITS = List.of(
            "Variant", "variant", "Color", "Type", "MainGene", "HiddenGene", "powered", "IsBaby",
            "Size", "RabbitType", "CatType", "ChestedHorse", "pattern", "Pattern", "Markings");

    public static EntityEntry fromTarget(Entity entity) {
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        CompoundTag data = snapshot(entity);
        CompoundTag traits = new CompoundTag();
        for (String key : TRAITS) {
            Tag value = data.get(key);
            if (value instanceof NumericTag || value instanceof StringTag) traits.put(key, value);
        }
        if (entity instanceof net.minecraft.world.entity.item.ItemEntity) {
            //#if MC >= 1.21.5
            Tag itemId = data.getCompoundOrEmpty("Item").get("id");
            //#else
            //$$ Tag itemId = data.getCompound("Item").get("id");
            //#endif
            if (itemId instanceof StringTag) {
                var item = new CompoundTag();
                item.put("id", itemId);
                traits.put("Item", item);
            }
        }
        return traits.isEmpty() ? new EntityEntry(id, "", null) : new EntityEntry(id, traits.toString(), traits);
    }

    public boolean sameSelector(String text) {
        var other = parse(text);
        return other != null && id.equals(other.id) && Objects.equals(condition, other.condition);
    }

    public static Index<Boolean> compile(List<String> entries, Set<String> invalid) {
        var result = new Index<Boolean>();
        for (String text : entries) {
            if (text == null || text.isBlank()) continue;
            if (!result.add(parse(text), true)) invalid.add(text);
        }
        return result;
    }

    /** Build on config changes, then publish without mutation. Specific rules precede the type fallback. */
    public static final class Index<T> {
        private record Match<T>(CompoundTag condition, T value) {}
        private final Map<EntityType<?>, T> defaults = new IdentityHashMap<>();
        private final Map<EntityType<?>, List<Match<T>>> conditions = new IdentityHashMap<>();

        public boolean add(EntityEntry entry, T value) {
            if (entry == null) return false;
            var type = BuiltInRegistries.ENTITY_TYPE.getOptional(entry.id).orElse(null);
            if (type == null) return false;
            if (entry.condition == null) defaults.put(type, value);
            else conditions.computeIfAbsent(type, ignored -> new ArrayList<>()).add(new Match<>(entry.condition, value));
            return true;
        }

        public boolean isEmpty() { return defaults.isEmpty() && conditions.isEmpty(); }
        public boolean contains(Entity entity) { return resolve(entity) != null; }

        public T resolve(Entity entity) {
            var type = entity.getType();
            var tests = conditions.get(type);
            if (tests != null) {
                var data = snapshot(entity);
                for (var test : tests) {
                    if (NbtUtils.compareNbt(test.condition, data, true)) return test.value;
                }
            }
            return defaults.get(type);
        }
    }
}
