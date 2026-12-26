package io.github.halfmasa.xaerobinding.mixin;

import java.util.List;
import java.util.Set;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.ClassReader;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class XaeroMixinPlugin implements IMixinConfigPlugin
{
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName)
    {
        //#if MC == 26.3
        if (mixinClassName.contains(".mixin.Voxy") || mixinClassName.contains(".mixin.voxy."))
        {
            boolean supported = FabricLoader.getInstance().getModContainer("voxy")
                    .map(mod -> mod.getMetadata().getVersion().getFriendlyString().equals("0.2.20-beta"))
                    .orElse(false);
            if (!supported) return false;
            boolean reese = mixinClassName.endsWith("ReeseSliderMixin");
            if (reese && !FabricLoader.getInstance().isModLoaded("reeses-sodium-options")) return false;
            if (reese || mixinClassName.endsWith("SodiumSliderMixin"))
            {
                // The two optional frontends can change independently of Voxy's storage API.
                ClassNode row = readClass(targetClassName.replace('.', '/'));
                if (row == null || row.fields.stream().noneMatch(f -> f.name.equals("option")
                        && f.desc.equals("Lnet/caffeinemc/mods/sodium/client/config/structure/IntegerOption;"))) return false;
                String prefix = reese ? "slider" : "getSlider";
                String click = reese ? "controlMouseClicked" : "mouseClicked";
                return row.methods.stream().anyMatch(m -> m.name.equals(prefix + "X") && m.desc.equals("()I"))
                        && row.methods.stream().anyMatch(m -> m.name.equals(prefix + "Y") && m.desc.equals("()I"))
                        && row.methods.stream().anyMatch(m -> m.name.equals("isMouseOverSlider") && m.desc.equals("(DD)Z"))
                        && row.methods.stream().anyMatch(m -> m.name.equals(click)
                                && m.desc.equals("(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"));
            }
            return true;
        }
        //#endif
        // Advancements Fullscreen owns the same window, tab and widget geometry.
        // Keep the entire layout together: the other hooks rely on AdvancementViewport.
        if (mixinClassName.startsWith("io.github.halfmasa.xaerobinding.mixin.advancement.")) {
            FabricLoader loader = FabricLoader.getInstance();
            //#if MC >= 1.21.10
            if (loader.isModLoaded("betteradvancements")) return false;
            //#endif
            return !loader.isModLoaded("advancementsfullscreen");
        }
        if (mixinClassName.endsWith("ContainerComparatorScreenMixin"))
        {
            //#if MC >= 1.21.1
            return true;
            //#else
            //$$ return false;
            //#endif
        }
        if (mixinClassName.endsWith("PlacementPreviewTweakerooAccessor")) {
            //#if MC >= 1.21.1
            return io.github.halfmasa.xaerobinding.compat.RenderPipelineCompatibility.SUPPORTED_TWEAKEROO;
            //#else
            //$$ return false;
            //#endif
        }
        if (mixinClassName.endsWith("CustomSodiumBlockFilterMixin") || mixinClassName.endsWith("CustomSodiumBlockFaceFilterMixin")
                || mixinClassName.endsWith("FilteredLightSodiumMixin")
                || mixinClassName.endsWith("SodiumLiquidFaceMixin")
                || mixinClassName.endsWith("CustomSodiumBlockOcclusionMixin")) {
            //#if MC >= 1.21.1
            return io.github.halfmasa.xaerobinding.compat.RenderPipelineCompatibility.SUPPORTED_SODIUM_CHUNKS;
            //#else
            //$$ return false;
            //#endif
        }
        if (mixinClassName.endsWith("CustomBlockModelFilterMixin") || mixinClassName.endsWith("CustomBlockEntityFilterMixin") || mixinClassName.endsWith("CustomBlockOutlineFilterMixin")) {
            //#if MC >= 1.21.1
            return true;
            //#else
            //$$ return false;
            //#endif
        }
        //#if MC >= 1.21.1
        if (mixinClassName.endsWith("FluidTransparencyVanillaMixin") || mixinClassName.endsWith("FluidTransparencyLegacyLayerMixin"))
            return !io.github.halfmasa.xaerobinding.compat.RenderPipelineCompatibility.SODIUM_LOADED;
        if (mixinClassName.endsWith("FluidTransparencySodiumLayerMixin") ||
                mixinClassName.endsWith("FluidTransparencySodiumColorMixin")) {
            return io.github.halfmasa.xaerobinding.compat.RenderPipelineCompatibility.SUPPORTED_SODIUM_FLUIDS;
        }
        //#endif
        if (mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1).startsWith("JadeBarrel"))
        {
            //#if MC >= 1.21.1
            return JadeBarrelCompatibility.SUPPORTED;
            //#else
            //$$ return false;
            //#endif
        }
        //#if MC < 1.21.8
        //$$ if (mixinClassName.endsWith("BookEditScreenMixin") ||
                //$$ mixinClassName.endsWith("BookEditDisplayCacheMixin"))
        //$$ {
            // Caxton replaces both book layout and its index mapping. Keep the
            // complete vanilla-layout spacing pair out of that pipeline.
            //$$ return !FabricLoader.getInstance().isModLoaded("caxton");
        //$$ }
        //#endif
        if (mixinClassName.endsWith("MapDisplayMiniHudMixin") || mixinClassName.endsWith("MapDisplayMiniHudTextMixin"))
        {
            return FabricLoader.getInstance().isModLoaded("minihud");
        }
        if (mixinClassName.endsWith("TweakerooFreeCameraFlightMixin"))
        {
            return FabricLoader.getInstance().isModLoaded("tweakeroo");
        }
        if (mixinClassName.contains("MiniHudPreview"))
        {
            //#if MC >= 1.21.1
            return FabricLoader.getInstance().isModLoaded("minihud");
            //#else
            //$$ return false;
            //#endif
        }
        if (mixinClassName.endsWith("CreativeScreenPositionMixin"))
        {
            //#if MC >= 1.21.1
            return true;
            //#else
            //$$ return false;
            //#endif
        }
        if (mixinClassName.endsWith("BossHealthOverlayMixin") ||
                mixinClassName.endsWith("LerpingBossEventAccessor") ||
                mixinClassName.endsWith("AutoEatUseMixin") || mixinClassName.endsWith("AutoEatInventorySyncMixin") ||
                mixinClassName.endsWith("AutoEatInputMixin") || mixinClassName.endsWith("SilentFoodEffectsMixin") ||
                mixinClassName.endsWith("SilentFoodNutritionMixin") || mixinClassName.endsWith("InvisibleBlockMarkerMixin") ||
                mixinClassName.endsWith("BlockMarkerStateMixin") ||
                mixinClassName.endsWith("BlockMarkerVisibilityMixin") ||
                mixinClassName.endsWith("MinecraftSwingContextMixin") ||
                mixinClassName.endsWith("LivingEntitySwingTrackingMixin") ||
                mixinClassName.endsWith("RemoveSwingAnimationMixin") ||
                mixinClassName.endsWith("RemoveItemCooldownOverlayMixin") ||
                mixinClassName.endsWith("WitherBossEventAccessor") || mixinClassName.endsWith("DragonFightBossEventAccessor"))
        {
            //#if MC >= 1.21.1
            return true;
            //#else
            //$$ return false;
            //#endif
        }
        if (mixinClassName.endsWith("ItemDespawnLegacyMiniHudMixin"))
        {
            return FabricLoader.getInstance().isModLoaded("minihud");
        }
        if (mixinClassName.endsWith("EntityGlowColorMixin") ||
                mixinClassName.endsWith("MinecraftEntityGlowMixin"))
        {
            //#if MC < 1.21.10
            return true;
            //#else
            //$$ return false;
            //#endif
        }
        if (mixinClassName.endsWith("BlockGlowLevelRendererMixin"))
        {
            return true;
        }
        if (mixinClassName.endsWith("PrinterZxyInventoryRefillMixin"))
        {
            return !hasPrinterCoordinator() && !hasPrinterInventoryCheck() && hasPrinterZxyInventoryCheck();
        }
        if (mixinClassName.endsWith("PrinterMaterialRequestMixin") || mixinClassName.endsWith("PrinterInventoryRefillMixin"))
        {
            boolean coordinator = hasPrinterCoordinator();
            return mixinClassName.endsWith("PrinterMaterialRequestMixin") ? coordinator : !coordinator && hasPrinterInventoryCheck();
        }
    //#if MC >= 1.21.1
        if (mixinClassName.endsWith("LitematicaSaveBlockFilterMixin") ||
                mixinClassName.endsWith("LitematicaDeleteBlockFilterMixin") ||
                mixinClassName.endsWith("LitematicaAreaDeleteBlockFilterMixin") ||
                mixinClassName.endsWith("LitematicaPasteDirectBlockFilterMixin") ||
                mixinClassName.endsWith("LitematicaPasteCommandBlockFilterMixin") ||
                mixinClassName.endsWith("LitematicaTaskWorldAccessor") ||
                mixinClassName.endsWith("LitematicaFilteredContainerAccessor"))
            return FabricLoader.getInstance().isModLoaded("litematica");
    //#endif
        if (mixinClassName.endsWith("LitematicaEasyPlaceRefillMixin") ||
                mixinClassName.endsWith("LitematicaLegacyEasyPlaceRefillMixin"))
        {
            return FabricLoader.getInstance().isModLoaded("litematica");
        }
        if (mixinClassName.endsWith("MinimapWorldStateUpdaterMixin"))
        {
            return FabricLoader.getInstance().isModLoaded("xaerominimap");
        }
        if (mixinClassName.endsWith("WorldMapProcessorMixin"))
        {
            return FabricLoader.getInstance().isModLoaded("xaeroworldmap");
        }
        if (mixinClassName.endsWith("SodiumFluidRendererMixin") ||
                mixinClassName.endsWith("SodiumLevelSliceFluidMixin"))
        {
            return FabricLoader.getInstance().isModLoaded("sodium");
        }
        if (mixinClassName.endsWith("KeepModMenuScrollMixin"))
        {
            return FabricLoader.getInstance().isModLoaded("modmenu");
        }
        if (mixinClassName.endsWith("TweakerooMarkerParticleEngineMixin")
                || mixinClassName.endsWith("TweakerooMarkerParticleConfigMixin"))
        {
            //#if MC >= 1.21.1
            return FabricLoader.getInstance().isModLoaded("tweakeroo");
            //#else
            //$$ return false;
            //#endif
        }
        if (mixinClassName.endsWith("TweakerooConfigListMixin"))
        {
            return FabricLoader.getInstance().isModLoaded("tweakeroo");
        }
        if (mixinClassName.endsWith("ConfluxMapCombinedWaypointListMixin"))
        {
            //#if MC >= 1.21.1
            return FabricLoader.getInstance().isModLoaded("confluxmap") &&
                    io.github.halfmasa.xaerobinding.compat.ConfluxMapCapabilities.combinedList();
            //#else
            //#if MC >= 1.21.1
            //$$ return FabricLoader.getInstance().isModLoaded("confluxmap");
            //#else
            //$$ return false;
            //#endif
            //#endif
        }
        //#if MC >= 1.21.1
        if (mixinClassName.endsWith("ConfluxMapSurfaceTeleportMixin"))
            return FabricLoader.getInstance().isModLoaded("confluxmap") &&
                    !io.github.halfmasa.xaerobinding.compat.ConfluxMapCapabilities.event("teleportLandingResolve") &&
                    io.github.halfmasa.xaerobinding.compat.ConfluxMapCapabilities.legacyTeleport();
        if (mixinClassName.endsWith("ConfluxMapTeleportScreenMixin")) return false;
        if (mixinClassName.endsWith("ConfluxMapWaypointListMixin"))
            return FabricLoader.getInstance().isModLoaded("confluxmap") &&
                    !io.github.halfmasa.xaerobinding.compat.ConfluxMapCapabilities.event("waypointListOpening");
        //#endif
        if (mixinClassName.endsWith("ConfluxMapWaypointListMixin") ||
                mixinClassName.endsWith("ConfluxMapDualWaypointListMixin") ||
                mixinClassName.endsWith("ConfluxMapTeleportScreenMixin"))
        {
            return FabricLoader.getInstance().isModLoaded("confluxmap");
        }
        if (mixinClassName.contains("ReiItemHistory"))
        {
            return FabricLoader.getInstance().isModLoaded("roughlyenoughitems");
        }
        if (mixinClassName.contains("JeiItemHistory") || mixinClassName.endsWith("JeiItemGiveHistoryMixin"))
        {
            return FabricLoader.getInstance().isModLoaded("jei");
        }
        return true;
    }

    public static boolean supportsPrinterRefill()
    {
        return hasPrinterCoordinator() || hasPrinterInventoryCheck() || hasPrinterZxyInventoryCheck();
    }

    private static boolean hasPrinterCoordinator()
    {
        return hasMethod("me/aleksilassila/litematica/printer/integration/inventory/MaterialRequestCoordinator",
                "request", "(Ljava/util/List;L" + itemClassName() +
                ";Lme/aleksilassila/litematica/printer/integration/inventory/MaterialRequest$Source;)Lme/aleksilassila/litematica/printer/integration/inventory/MaterialReservation;");
    }

    private static boolean hasPrinterInventoryCheck()
    {
        return hasMethod("me/aleksilassila/litematica/printer/utils/InventoryUtils", "playerHasAccessToItems",
                "(L" + localPlayerClassName() + ";[L" + itemClassName() + ";)Z");
    }

    private static String itemClassName()
    {
        //#if MC >= 26.0
        return "net/minecraft/world/item/Item";
        //#else
        //$$ return FabricLoader.getInstance().getMappingResolver().mapClassName("intermediary", "net.minecraft.class_1792").replace('.', '/');
        //#endif
    }

    private static boolean hasPrinterZxyInventoryCheck()
    {
        return hasMethod("me/aleksilassila/litematica/printer/printer/zxy/inventory/InventoryUtils", "switchToItems",
                "(L" + localPlayerClassName() + ";[L" + itemClassName() + ";)Z");
    }

    private static String localPlayerClassName()
    {
        //#if MC >= 26.0
        return "net/minecraft/client/player/LocalPlayer";
        //#else
        //$$ return FabricLoader.getInstance().getMappingResolver().mapClassName("intermediary", "net.minecraft.class_746").replace('.', '/');
        //#endif
    }

    //#if MC >= 1.21.1
    private static final class JadeBarrelCompatibility
    {
        private static final boolean SUPPORTED = FabricLoader.getInstance().isModLoaded("jade") && hasBarrelTargets();

        private static boolean hasBarrelTargets()
        {
            //#if MC >= 26.0
            String compoundTag = "net/minecraft/nbt/CompoundTag";
            String streamCodec = "net/minecraft/network/codec/StreamCodec";
            //#else
            //$$ var mappings = FabricLoader.getInstance().getMappingResolver();
            //$$ String compoundTag = mappings.mapClassName("intermediary", "net.minecraft.class_2487").replace('.', '/');
            //$$ String streamCodec = mappings.mapClassName("intermediary", "net.minecraft.class_9139").replace('.', '/');
            //#endif
            return hasMethod("snownee/jade/impl/BlockAccessorClientHandler", "requestData",
                            "(Lsnownee/jade/api/BlockAccessor;Ljava/util/List;)V")
                    && hasReplyTargets("(L" + compoundTag + ";)V")
                    && hasMethod("snownee/jade/addon/universal/ItemStorageProvider$Extension", "getClientGroups",
                            "(Lsnownee/jade/api/Accessor;Ljava/util/List;)Ljava/util/List;")
                    && hasStorageCodec("L" + streamCodec + ";");
        }

        private static boolean hasReplyTargets(String descriptor)
        {
            //#if MC >= 1.21.10
            String tickHandler = "snownee/jade/overlay/WailaTickHandler";
            return hasMethod(tickHandler, "setData", descriptor) && hasMethod(tickHandler, "tickClient", "()V");
            //#else
            //$$ return hasMethod("snownee/jade/impl/ObjectDataCenter", "setServerData", descriptor);
            //#endif
        }

        private static boolean hasStorageCodec(String descriptor)
        {
            ClassNode node = readClass("snownee/jade/addon/universal/ItemStorageProvider");
            return node != null && node.fields.stream().anyMatch(field -> field.name.equals("STREAM_CODEC")
                    && field.desc.equals(descriptor) && (field.access & org.objectweb.asm.Opcodes.ACC_STATIC) != 0);
        }
    }
    //#endif

    private static boolean hasMethod(String name, String method, String descriptor)
    {
        ClassNode node = readClass(name);
        return node != null && node.methods.stream().anyMatch(entry -> entry.name.equals(method) && entry.desc.equals(descriptor));
    }

    private static ClassNode readClass(String name)
    {
        try (var stream = XaeroMixinPlugin.class.getClassLoader().getResourceAsStream(name + ".class"))
        {
            if (stream == null) return null;
            ClassNode node = new ClassNode();
            new ClassReader(stream).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        }
        catch (java.io.IOException | RuntimeException e) { return null; }
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
