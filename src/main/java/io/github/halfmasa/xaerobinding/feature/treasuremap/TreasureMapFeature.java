package io.github.halfmasa.xaerobinding.feature.treasuremap;

//#if MC >= 1.21.1
import io.github.halfmasa.xaerobinding.compat.MinecraftClientCompat;
import io.github.halfmasa.xaerobinding.config.Configs;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.saveddata.maps.MapId;
//#if MC >= 26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.level.Level;
import org.joml.Vector2f;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.Locale;
import java.util.Set;

/** Client-only: never reads a guessed map center or requests a server locate. */
public final class TreasureMapFeature
{
    private static final String KEY = "halfmasa.feature.treasure_map.";
    private static final Set<String> EXPLORER = Set.of(
            "mansion", "monument", "village_desert", "village_plains",
            "village_savanna", "village_snowy", "village_taiga", "jungle_temple",
            "swamp_hut", "trial_chambers", "abandoned_camp", "ancient_city",
            "desert_pyramid", "mineshaft", "ocean_ruin_warm", "ocean_ruin_cold",
            "pillager_outpost", "shipwreck", "ruined_portal", "igloo",
            "trail_ruins");
    private static final String[] DIRECTIONS = {"south", "southwest", "west",
            "northwest", "north", "northeast", "east", "southeast"};

    // Two immutable component references, not map IDs, item stacks or worlds.
    private static MapDecorations cachedA, cachedB;
    private static List<Target> targetsA = List.of(), targetsB = List.of();
    private static boolean explorerA, explorerB;

    private record Target(String id, String type, double x, double z, boolean vanilla)
    {
        int blockX() { return (int) Math.floor(x); }
        int blockZ() { return (int) Math.floor(z); }
    }
    private record Held(ItemStack stack, List<Target> targets) {}
    private record HudBounds(int left, int top, int right, int bottom)
    {
        boolean overlaps(int x, int y, int width, int height)
        {
            return x < right && x + width > left && y < bottom && y + height > top;
        }
    }

    private static HudBounds miniHudBounds;
    private static boolean measuringMiniHud;

    private TreasureMapFeature() {}

    public static void beginHudFrame()
    {
        miniHudBounds = null;
        measuringMiniHud = false;
    }

    public static void setMeasuringMiniHud(boolean measuring)
    {
        measuringMiniHud = measuring && enabled() && Configs.TREASURE_MAP_HUD.getBooleanValue()
                && Configs.TREASURE_MAP_AVOID_MINIHUD.getBooleanValue();
    }

    //#if MC >= 26.1.2
    public static void recordMiniHudLine(GuiGraphicsExtractor graphics, String text, int x, int y)
    //#else
    //$$ public static void recordMiniHudLine(GuiGraphics graphics, String text, int x, int y)
    //#endif
    {
        if (!measuringMiniHud || text.isEmpty()) return;
        int textWidth = Minecraft.getInstance().font.width(text);
        //#if MC >= 1.21.8
        var start = graphics.pose().transformPosition(x - 2, y - 2, new Vector2f());
        var end = graphics.pose().transformPosition(x + textWidth + 2, y + 11, new Vector2f());
        //#else
        //$$ var pose = graphics.pose().last().pose();
        //$$ var start = pose.transformPosition(new org.joml.Vector3f(x - 2, y - 2, 0));
        //$$ var end = pose.transformPosition(new org.joml.Vector3f(x + textWidth + 2, y + 11, 0));
        //#endif
        int left = (int)Math.floor(start.x), top = (int)Math.floor(start.y);
        int right = (int)Math.ceil(end.x), bottom = (int)Math.ceil(end.y);
        if (miniHudBounds != null)
        {
            left = Math.min(left, miniHudBounds.left);
            top = Math.min(top, miniHudBounds.top);
            right = Math.max(right, miniHudBounds.right);
            bottom = Math.max(bottom, miniHudBounds.bottom);
        }
        miniHudBounds = new HudBounds(left, top, right, bottom);
    }

    private static int[] avoidMiniHud(int x, int y, int width, int height, int screenWidth, int screenHeight)
    {
        int[] position = {x, y};
        HudBounds occupied = miniHudBounds;
        if (occupied == null || !occupied.overlaps(x, y, width, height)) return position;
        int gap = 4;
        int[][] candidates = {{x, occupied.bottom + gap}, {x, occupied.top - gap - height},
                {occupied.right + gap, y}, {occupied.left - gap - width, y}};
        int bestDistance = Integer.MAX_VALUE;
        for (int[] candidate : candidates)
        {
            int cx = candidate[0], cy = candidate[1];
            if (cx < 0 || cy < 0 || cx + width > screenWidth || cy + height > screenHeight) continue;
            int distance = Math.abs(cx - x) + Math.abs(cy - y);
            if (distance < bestDistance)
            {
                position = candidate;
                bestDistance = distance;
            }
        }
        return position;
    }

    private static boolean enabled() { return Configs.TREASURE_MAP_COORDINATES.getBooleanValue(); }

    private static boolean isMap(ItemStack stack)
    {
        return !stack.isEmpty() && stack.has(DataComponents.MAP_ID);
    }

    private static boolean isKnownExplorerItem(ItemStack stack)
    {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return id.equals("minecraft:buried_treasure_map") ||
                (Configs.TREASURE_MAP_EXPLORER.getBooleanValue() && id.startsWith("minecraft:") &&
                 id.endsWith("_map") && !id.equals("minecraft:filled_map"));
    }

    private static List<Target> resolve(ItemStack stack)
    {
        if (!isMap(stack)) return List.of();
        MapDecorations component = stack.get(DataComponents.MAP_DECORATIONS);
        if (component == null) return List.of();
        boolean explorer = Configs.TREASURE_MAP_EXPLORER.getBooleanValue();
        if (component == cachedA && explorer == explorerA) return targetsA;
        if (component == cachedB && explorer == explorerB) return targetsB;
        ArrayList<Target> result = new ArrayList<>();
        for (var decoration : component.decorations().entrySet())
        {
            var entry = decoration.getValue();
            String type = entry.type().unwrapKey().map(k -> k.identifier().toString()).orElse("");
            boolean vanilla = type.equals("minecraft:red_x") ||
                    (type.startsWith("minecraft:") && EXPLORER.contains(type.substring(10)));
            boolean treasure = type.equals("minecraft:red_x");
            // Custom map decorations are accepted only with explicit opt-in by ID.
            boolean custom = explorer && Configs.TREASURE_MAP_CUSTOM_TYPES.getStrings().contains(type);
            if (!(treasure || explorer && vanilla || custom)) continue;
            if (!Double.isFinite(entry.x()) || !Double.isFinite(entry.z()) ||
                    Math.abs(entry.x()) > 30_000_000 || Math.abs(entry.z()) > 30_000_000) continue;
            result.add(new Target(decoration.getKey(), type, entry.x(), entry.z(), vanilla));
        }
        result.sort(Comparator.comparing(Target::id));
        cachedB = cachedA; targetsB = targetsA; explorerB = explorerA;
        cachedA = component; explorerA = explorer; targetsA = List.copyOf(result);
        return targetsA;
    }

    // Custom type changes invalidate the tiny cache before the next parse.
    public static void clearCache()
    {
        cachedA = cachedB = null;
        targetsA = targetsB = List.of();
    }

    private static Component coordinates(Target t)
    {
        return Component.translatable(KEY + "coordinates", t.blockX(), t.blockZ());
    }

    private static boolean canMeasure(Minecraft mc, Target target)
    {
        // The item decoration contains no dimension. Vanilla exploration targets are
        // normally Overworld structures; custom targets never assume a dimension.
        return target.vanilla && mc.player != null && mc.level != null &&
                mc.level.dimension().equals(Level.OVERWORLD);
    }

    private static Component relative(Minecraft mc, Target target)
    {
        boolean distance = Configs.TREASURE_MAP_DISTANCE.getBooleanValue();
        boolean direction = Configs.TREASURE_MAP_DIRECTION.getBooleanValue();
        if ((!distance && !direction) || !canMeasure(mc, target)) return null;
        double dx = target.x - mc.player.getX(), dz = target.z - mc.player.getZ();
        double meters = Math.hypot(dx, dz);
        int index = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45.0), 8);
        Component compass = Component.translatable(KEY + (meters < 0.5 ? "here" : DIRECTIONS[index]));
        String value = String.format(Locale.ROOT, "%.1f", meters);
        if (distance && direction) return Component.translatable(KEY + "relative_both", value, compass);
        return distance ? Component.translatable(KEY + "distance", value) :
                Component.translatable(KEY + "direction", compass);
    }

    private record MapCenter(int x, int z) {}

    private static final int CENTER_CACHE_LIMIT = 128;
    private static final LinkedHashMap<MapId, CompletableFuture<MapCenter>> CENTER_REQUESTS =
            new LinkedHashMap<>(16, 0.75f, true);
    private static WeakReference<IntegratedServer> centerServer = new WeakReference<>(null);

    private static Component mapCenterLine(Minecraft client, ItemStack stack)
    {
        MapCenter center = mapCenter(client, stack);
        if (center != null) return Component.translatable(KEY + "map_center", center.x(), center.z());
        return Component.translatable(KEY + (client.getSingleplayerServer() == null
                ? "map_center_unsynced" : "map_center_unavailable"));
    }

    private static MapCenter mapCenter(Minecraft client, ItemStack stack)
    {
        IntegratedServer server = client.getSingleplayerServer();
        if (server != centerServer.get())
        {
            CENTER_REQUESTS.clear();
            centerServer = new WeakReference<>(server);
        }
        MapId id = stack.get(DataComponents.MAP_ID);
        if (server == null || client.level == null || id == null) return null;

        // Saved map data is owned by the server thread. Cache only immutable coordinates.
        var request = CENTER_REQUESTS.get(id);
        if (request == null)
        {
            if (CENTER_REQUESTS.size() >= CENTER_CACHE_LIMIT) CENTER_REQUESTS.pollFirstEntry();
            request = server.submit(() -> {
                var level = server.overworld();
                var data = level == null ? null : level.getMapData(id);
                return data == null ? null : new MapCenter(data.centerX, data.centerZ);
            });
            CENTER_REQUESTS.put(id, request);
        }
        return request.isCompletedExceptionally() ? null : request.getNow(null);
    }

    private static void addMapInfo(Minecraft client, ItemStack stack, List<Component> lines)
    {
        var id = stack.get(DataComponents.MAP_ID);
        if (id == null) return;
        lines.add(Component.translatable(KEY + "map_id", id.id()));
        var data = client.level == null ? null : client.level.getMapData(id);
        if (data != null)
        {
            lines.add(Component.translatable(KEY + "map_scale", 1 << data.scale, 128 << data.scale, 128 << data.scale));
            if (data.locked) lines.add(Component.translatable(KEY + "map_locked"));
        }
    }

    public static void addTooltip(ItemStack stack, List<Component> lines)
    {
        if (!enabled() || !Configs.TREASURE_MAP_TOOLTIP.getBooleanValue() || !isMap(stack)) return;
        Minecraft mc = Minecraft.getInstance();
        addMapInfo(mc, stack, lines);
        List<Target> targets = resolve(stack);
        if (targets.isEmpty())
        {
            Component line = isKnownExplorerItem(stack)
                    ? Component.translatable(KEY + "unavailable") : mapCenterLine(mc, stack);
            lines.add(line.copy().withStyle(ChatFormatting.GRAY));
            return;
        }
        for (Target t : targets)
        {
            lines.add(coordinates(t).copy().withStyle(ChatFormatting.GOLD));
            Component info = relative(mc, t);
            if (info != null) lines.add(info.copy().withStyle(ChatFormatting.GREEN));
        }
        if (Configs.TREASURE_MAP_ACCURACY.getBooleanValue())
            lines.add(Component.translatable(KEY + "accuracy").withStyle(ChatFormatting.GRAY));
    }

    private static Held held(Minecraft mc)
    {
        if (mc.player == null || mc.level == null) return null;
        ItemStack main = mc.player.getMainHandItem(), off = mc.player.getOffhandItem();
        List<Target> a = resolve(main);
        if (!a.isEmpty()) return new Held(main, a);
        List<Target> b = resolve(off);
        if (!b.isEmpty()) return new Held(off, b);
        if (isMap(main)) return new Held(main, a);
        if (isMap(off)) return new Held(off, b);
        return null;
    }

    public static boolean copyHeldCoordinates()
    {
        if (!enabled()) return false;
        Minecraft mc = Minecraft.getInstance();
        Held held = held(mc);
        if (held == null) return false;
        StringBuilder copied = new StringBuilder();
        if (held.targets.isEmpty())
        {
            boolean explorer = isKnownExplorerItem(held.stack);
            MapCenter center = explorer ? null : mapCenter(mc, held.stack);
            if (center == null)
            {
                Component message = explorer ? Component.translatable(KEY + "unavailable") : mapCenterLine(mc, held.stack);
                MinecraftClientCompat.setOverlayMessage(mc, message, false);
                return false;
            }
            copied.append(center.x()).append(", ").append(center.z());
        }
        for (Target t : held.targets)
        {
            if (!copied.isEmpty()) copied.append('\n');
            copied.append(t.blockX()).append(", ").append(t.blockZ());
        }
        mc.keyboardHandler.setClipboard(copied.toString());
        MinecraftClientCompat.setOverlayMessage(mc, Component.translatable(KEY + "copied"), false);
        return true;
    }

    //#if MC >= 26.1.2
    public static void renderHud(GuiGraphicsExtractor graphics)
    //#else
    //$$ public static void renderHud(GuiGraphics graphics)
    //#endif
    {
        if (!enabled() || !Configs.TREASURE_MAP_HUD.getBooleanValue()) return;
        Minecraft mc = Minecraft.getInstance();
        if (MinecraftClientCompat.getScreen(mc) != null) return;
        Held held = held(mc);
        if (held == null) return;
        ArrayList<Component> lines = new ArrayList<>();
        lines.add(held.stack.getHoverName());
        addMapInfo(mc, held.stack, lines);
        if (held.targets.isEmpty())
            lines.add(isKnownExplorerItem(held.stack)
                    ? Component.translatable(KEY + "unavailable") : mapCenterLine(mc, held.stack));
        for (Target target : held.targets)
        {
            lines.add(coordinates(target));
            Component info = relative(mc, target);
            if (info != null) lines.add(info);
            if (lines.size() >= 7) break; // Tooltip/copy remain complete.
        }
        if (Configs.TREASURE_MAP_ACCURACY.getBooleanValue() && !held.targets.isEmpty())
            lines.add(Component.translatable(KEY + "accuracy"));
        float scale = (float) Configs.TREASURE_MAP_HUD_SCALE.getDoubleValue();
        int width = lines.stream().mapToInt(mc.font::width).max().orElse(0) + 8;
        int height = lines.size() * 11 + 6;
        int x = Math.max(0, Math.min(Configs.TREASURE_MAP_HUD_X.getIntegerValue(), graphics.guiWidth() - (int)Math.ceil(width * scale)));
        int y = Math.max(0, Math.min(Configs.TREASURE_MAP_HUD_Y.getIntegerValue(), graphics.guiHeight() - (int)Math.ceil(height * scale)));
        int[] position = avoidMiniHud(x, y, (int)Math.ceil(width * scale), (int)Math.ceil(height * scale),
                graphics.guiWidth(), graphics.guiHeight());
        int color = 0xFF000000 | Configs.TREASURE_MAP_HUD_COLOR.getIntegerValue();
        //#if MC >= 1.21.8
        graphics.pose().pushMatrix();
        //#else
        //$$ graphics.pose().pushPose();
        //#endif
        try
        {
            //#if MC >= 1.21.8
            graphics.pose().translate(position[0], position[1]);
            graphics.pose().scale(scale, scale);
            //#else
            //$$ graphics.pose().translate(position[0], position[1], 0.0F);
            //$$ graphics.pose().scale(scale, scale, 1.0F);
            //#endif
            graphics.fill(0, 0, width, height, 0x88000000);
            for (int i = 0; i < lines.size(); i++)
                //#if MC >= 26.1.2
                graphics.text(mc.font, lines.get(i), 4, 4 + i * 11, color, true);
                //#else
                //$$ graphics.drawString(mc.font, lines.get(i), 4, 4 + i * 11, color, true);
                //#endif
        }
        finally
        {
            //#if MC >= 1.21.8
            graphics.pose().popMatrix();
            //#else
            //$$ graphics.pose().popPose();
            //#endif
        }
    }
}
//#else
//$$ public final class TreasureMapFeature {}
//#endif
