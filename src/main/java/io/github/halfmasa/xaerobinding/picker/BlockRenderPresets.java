package io.github.halfmasa.xaerobinding.picker;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
//#if MC >= 1.21.11
import net.minecraft.resources.Identifier;
//#else
//$$ import net.minecraft.resources.ResourceLocation;
//#endif

final class BlockRenderPresets {
    record Preset(String key, List<String> ids) {}

    static final List<String> LIQUIDS = List.of("minecraft:lava", "minecraft:water");
    static final List<Preset> ALL = List.of(minerals());

    private static Preset minerals() {
        // Each liquid block covers both the source and flowing fluid states.
        var ids = new ArrayList<String>();
        //#if MC >= 1.21.11
        for (Identifier id : BuiltInRegistries.BLOCK.keySet()) {
        //#else
        //$$ for (ResourceLocation id : BuiltInRegistries.BLOCK.keySet()) {
        //#endif
            if (id.getNamespace().equals("minecraft") &&
                    (id.getPath().endsWith("_ore") || id.getPath().equals("ancient_debris")))
                ids.add(id.toString());
        }
        ids.sort(String::compareTo);
        ids.addAll(LIQUIDS);
        return new Preset("ores", List.copyOf(ids));
    }
}
