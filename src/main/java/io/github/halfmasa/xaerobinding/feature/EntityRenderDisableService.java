package io.github.halfmasa.xaerobinding.feature;

//#if MC >= 1.21.1
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
//#if MC >= 1.21.1
import net.minecraft.resources.Identifier;
//#else
//$$ import net.minecraft.resources.ResourceLocation;
//#endif
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import io.github.halfmasa.xaerobinding.XaeroWorldBinding;
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.config.EntityRenderDisableMode;

/** Immutable type rules are replaced only when configuration changes, never per entity/frame. */
public final class EntityRenderDisableService
{
    private record Rules(EntityEntry.Index<Boolean> whitelist, EntityEntry.Index<Boolean> blacklist) {}
    private static volatile Rules rules = new Rules(new EntityEntry.Index<>(), new EntityEntry.Index<>());
    private EntityRenderDisableService() {}

    public static void reload()
    {
        var invalid = new java.util.LinkedHashSet<String>();
        rules = new Rules(normalize(Configs.ENTITY_RENDER_DISABLE_WHITELIST.getStrings(), invalid),
                normalize(Configs.ENTITY_RENDER_DISABLE_BLACKLIST.getStrings(), invalid));
        if (!invalid.isEmpty()) XaeroWorldBinding.LOGGER.warn("Ignoring invalid or unregistered entity rendering IDs: {}", invalid);
    }
    private static EntityEntry.Index<Boolean> normalize(List<String> entries, Set<String> invalid) {
        return EntityEntry.compile(entries, invalid);
    }
    public static boolean isFiltering()
    {
        if (!Configs.CUSTOM_ENTITY_RENDER_DISABLE.getBooleanValue() || Minecraft.getInstance().level == null
                || HoldToShow.entityRenderingRestored()) return false;
        //#if MC >= 1.21.1
        return Configs.ENTITY_RENDER_DISABLE_MODE.getOptionListValue() != EntityRenderDisableMode.BLACKLIST || !rules.blacklist.isEmpty();
        //#else
        //$$ return Configs.ENTITY_RENDER_DISABLE_MODE.getOptionListValue() != EntityRenderDisableMode.WHITELIST || !rules.whitelist.isEmpty();
        //#endif
    }
    // List reloads replace the index, so identity also captures edits within a mode.
    static Object activeFilterKey()
    {
        if (!isFiltering()) return null;
        return switch ((EntityRenderDisableMode) Configs.ENTITY_RENDER_DISABLE_MODE.getOptionListValue())
        {
            case BLACKLIST -> rules.blacklist;
            case WHITELIST -> rules.whitelist;
            case NONE -> EntityRenderDisableMode.NONE;
        };
    }

    public static boolean shouldHide(Entity entity)
    {
        if (entity == null || !isFiltering()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player || entity == mc.getCameraEntity()) return false;
        return switch ((EntityRenderDisableMode)Configs.ENTITY_RENDER_DISABLE_MODE.getOptionListValue())
        {
            //#if MC >= 1.21.1
            case BLACKLIST -> rules.blacklist.contains(entity);
            case WHITELIST -> !rules.whitelist.contains(entity);
            //#else
            //$$ case BLACKLIST -> !rules.blacklist.contains(entity.getType());
            //$$ case WHITELIST -> rules.whitelist.contains(entity.getType());
            //#endif
            case NONE -> true;
        };
    }
}
//#endif
