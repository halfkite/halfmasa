package io.github.halfmasa.xaerobinding.compat;

//#if MC < 26.1
//$$ import net.fabricmc.loader.api.FabricLoader;
//$$ import org.objectweb.asm.ClassReader;
//$$ import org.objectweb.asm.Opcodes;
//$$ import org.objectweb.asm.tree.ClassNode;
//$$ import org.objectweb.asm.tree.MethodInsnNode;

//$$ /** Inspect class resources before Mixin loads either renderer. Both hooks must be usable. */
//$$ final class SodiumFluidCompatibility {
//$$     private static final String ROOT = "net/caffeinemc/mods/sodium/";
//$$     private static final String CLIENT = ROOT + "client/";
//$$     private static final String MATERIAL = CLIENT + "render/chunk/terrain/material/";

//$$     private static String minecraft(String name) {
//$$         return "L" + FabricLoader.getInstance().getMappingResolver()
//$$                 .mapClassName("intermediary", "net.minecraft." + name).replace('.', '/') + ";";
//$$     }

//$$     static boolean matches() {
//$$         ClassNode renderer = read(ROOT + "fabric/render/FluidRendererImpl");
//$$         ClassNode colors = read(CLIENT + "render/chunk/compile/pipeline/DefaultFluidRenderer");
//$$         ClassNode materials = read(MATERIAL + "DefaultMaterials");
//$$         if (renderer == null || colors == null || materials == null) return false;

//$$         String fluid = minecraft("class_3610");
//$$         String pos = minecraft("class_2338");
//$$         String level = "L" + CLIENT + "world/LevelSlice;";
//$$         String material = "L" + MATERIAL + "Material;";
//$$         String update = "(L" + CLIENT + "model/quad/ModelQuadViewMutable;" + level + pos
//$$                 + "L" + CLIENT + "model/light/LightPipeline;" + minecraft("class_2350")
//$$                 + "L" + CLIENT + "model/quad/properties/ModelQuadFacing;FL" + CLIENT
//$$                 + "model/color/ColorProvider;" + fluid + ")V";
//$$         if (colors.methods.stream().noneMatch(m -> m.name.equals("updateQuad") && m.desc.equals(update)
//$$                 && (m.access & Opcodes.ACC_STATIC) == 0)) return false;
//$$         if (colors.fields.stream().noneMatch(f -> f.name.equals("quadColors") && f.desc.equals("[I")
//$$                 && (f.access & Opcodes.ACC_STATIC) == 0)) return false;
//$$         if (materials.fields.stream().noneMatch(f -> f.name.equals("TRANSLUCENT") && f.desc.equals(material)
//$$                 && (f.access & Opcodes.ACC_STATIC) != 0)) return false;

//$$         String prefix = "(" + level + minecraft("class_2680") + fluid;
//$$         for (var method : renderer.methods) {
//$$             if (!method.name.equals("render") || !method.desc.startsWith(prefix)
//$$                     || (method.access & Opcodes.ACC_STATIC) != 0) continue;
//$$             for (var instruction : method.instructions) {
//$$                 if (instruction instanceof MethodInsnNode call && call.owner.equals(materials.name)
//$$                         && call.name.equals("forFluidState") && call.desc.equals("(" + fluid + ")" + material)) return true;
//$$             }
//$$         }
//$$         return false;
//$$     }

//$$     private static ClassNode read(String name) {
//$$         try (var in = SodiumFluidCompatibility.class.getClassLoader().getResourceAsStream(name + ".class")) {
//$$             if (in == null) return null;
//$$             ClassNode node = new ClassNode();
//$$             new ClassReader(in).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
//$$             return node;
//$$         } catch (java.io.IOException e) {
//$$             throw new java.io.UncheckedIOException("Cannot inspect " + name, e);
//$$         }
//$$     }
//$$ }
//#endif
