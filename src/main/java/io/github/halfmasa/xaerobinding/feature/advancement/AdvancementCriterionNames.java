//#if MC >= 1.21.1
package io.github.halfmasa.xaerobinding.feature.advancement;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
//#if MC >= 1.21.11
import net.minecraft.resources.Identifier;
//#else
//$$ import net.minecraft.resources.ResourceLocation;
//#endif

public final class AdvancementCriterionNames {
    private static final String TRIM_PREFIX = "armor_trimmed_";
    private static final String TRIM_SUFFIX = "_armor_trim_smithing_template_smithing_trim";

    private AdvancementCriterionNames() {
    }

    //#if MC >= 1.21.11
    public static Component resolve(Identifier advancement, String criterion, boolean singleCriterion,
    //#else
    //$$ public static Component resolve(ResourceLocation advancement, String criterion, boolean singleCriterion,
    //#endif
                                    Component description) {
        Language language = Language.getInstance();
        String explicit = advancement.toLanguageKey("halfmasa.advancement.criterion").replace('/', '.')
                + "." + criterion;
        if (language.has(explicit)) {
            return Component.translatable(explicit);
        }
        if (advancement.getNamespace().equals("minecraft")) {
            String key = vanillaNameKey(advancement.getPath(), criterion);
            if (key != null && language.has(key)) {
                return Component.translatable(key);
            }
            if (singleCriterion && !description.getString().isBlank()) {
                return description;
            }
        }
        return Component.literal(criterion);
    }

    private static String vanillaNameKey(String advancement, String criterion) {
        if ((advancement.equals("adventure/trim_with_all_exclusive_armor_patterns")
                || advancement.equals("adventure/trim_with_any_armor_pattern"))
                && criterion.startsWith(TRIM_PREFIX) && criterion.endsWith(TRIM_SUFFIX)) {
            String pattern = criterion.substring(TRIM_PREFIX.length(), criterion.length() - TRIM_SUFFIX.length());
            //#if MC >= 1.21.11
            Identifier id = Identifier.tryParse(pattern);
            //#else
            //$$ ResourceLocation id = ResourceLocation.tryParse(pattern);
            //#endif
            return id == null ? null : id.toLanguageKey("trim_pattern");
        }

        //#if MC >= 1.21.11
        Identifier id = Identifier.tryParse(criterion);
        //#else
        //$$ ResourceLocation id = ResourceLocation.tryParse(criterion);
        //#endif
        if (id == null) {
            return null;
        }
        return switch (advancement) {
            case "adventure/kill_a_mob", "adventure/kill_all_mobs", "husbandry/bred_all_animals" ->
                    id.toLanguageKey("entity");
            case "adventure/adventuring_time", "nether/explore_nether" -> id.toLanguageKey("biome");
            case "husbandry/balanced_diet", "husbandry/fishy_business", "husbandry/tactical_fishing",
                    "story/obtain_armor", "story/shiny_gear" -> id.toLanguageKey("item");
            case "husbandry/complete_catalogue" -> id.toLanguageKey("halfmasa.advancement.cat");
            case "husbandry/whole_pack" -> id.toLanguageKey("halfmasa.advancement.wolf");
            case "husbandry/leash_all_frog_variants" -> id.toLanguageKey("halfmasa.advancement.frog");
            default -> null;
        };
    }
}
//#endif
