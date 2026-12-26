package io.github.halfmasa.xaerobinding.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Stream;

import com.google.common.collect.ImmutableList;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import fi.dy.masa.malilib.config.ConfigUtils;
import fi.dy.masa.malilib.config.IConfigBase;
import fi.dy.masa.malilib.config.IConfigHandler;
import fi.dy.masa.malilib.config.options.ConfigBoolean;
import fi.dy.masa.malilib.config.options.ConfigBooleanHotkeyed;
import fi.dy.masa.malilib.config.options.ConfigColor;
import fi.dy.masa.malilib.config.options.ConfigDouble;
import fi.dy.masa.malilib.config.options.ConfigHotkey;
import fi.dy.masa.malilib.config.options.ConfigInteger;
import fi.dy.masa.malilib.config.options.ConfigOptionList;
import fi.dy.masa.malilib.config.options.ConfigString;
import fi.dy.masa.malilib.config.options.ConfigStringList;
import fi.dy.masa.malilib.hotkeys.IHotkey;
import fi.dy.masa.malilib.hotkeys.KeyAction;
import fi.dy.masa.malilib.hotkeys.KeybindSettings;
import fi.dy.masa.malilib.util.FileUtils;
//#if MC > 1.21.10
import fi.dy.masa.malilib.util.data.json.JsonUtils;
//#else
//$$ import fi.dy.masa.malilib.util.JsonUtils;
//#endif

import io.github.halfmasa.xaerobinding.XaeroWorldBinding;
import io.github.halfmasa.xaerobinding.compat.InputCompat;
import io.github.halfmasa.xaerobinding.feature.CustomSavesPath;

public final class Configs implements IConfigHandler
{
    private static final String CONFIG_DIRECTORY_NAME = "halfmasa";
    private static final String CONFIG_FILE_NAME = "halfmasa.json";
    //#if MC >= 1.21.1
    private static final int CONFIG_VERSION = 59;
    //#elseif MC >= 1.21.1
    //$$ private static final int CONFIG_VERSION = 58;
    //#else
    //$$ private static final int CONFIG_VERSION = 54;
    //#endif
    private static final String GENERIC_KEY = "halfmasa.config.generic";
    private static volatile boolean configLoaded;

    public static final ConfigHotkey OPEN_TOOLS = new ConfigHotkey(
            "openWaypointTools",
            "X,H").apply(GENERIC_KEY);

    //#if MC >= 1.21.1
    public static final ConfigBoolean CHINESE_MOD_LANGUAGE_FALLBACK = new ConfigBoolean(
            "chineseModLanguageFallback", true).apply(GENERIC_KEY);
    //#endif
    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed BETTER_REGISTRY_PICKER = new ConfigBooleanHotkeyed(
            "betterRegistryPicker", true, "").apply(GENERIC_KEY);
    private static final ConfigBoolean REGISTRY_PICKER_EXPANDED = new ConfigBoolean(
            "registryPickerExpanded", false).apply(GENERIC_KEY);
    public static final ConfigBoolean REGISTRY_PICKER_ENTRY_TOGGLE = new ConfigBoolean(
            "registryPickerEntryToggle", true).apply(GENERIC_KEY);
    public static final ConfigBoolean REGISTRY_PICKER_GROUPS = new ConfigBoolean(
            "registryPickerGroups", true).apply(GENERIC_KEY);
    public static final ConfigBoolean REGISTRY_PICKER_ENTITY_MODELS = new ConfigBoolean(
            "registryPickerEntityModels", true).apply(GENERIC_KEY);
    //#endif
    public static final List<IConfigBase> GENERIC = List.of(
            //#if MC >= 1.21.1
            CHINESE_MOD_LANGUAGE_FALLBACK,
            //#endif
            //#if MC >= 1.21.1
            BETTER_REGISTRY_PICKER, REGISTRY_PICKER_EXPANDED, REGISTRY_PICKER_ENTITY_MODELS,
            REGISTRY_PICKER_ENTRY_TOGGLE, REGISTRY_PICKER_GROUPS,
            //#endif
            OPEN_TOOLS);

    private static final String WAYPOINT_KEY = "halfmasa.config.waypoint";
    public static final ConfigBooleanHotkeyed ENABLE_WORLD_BINDING = new ConfigBooleanHotkeyed(
            "enableWorldBinding",
            false,
            "").apply(WAYPOINT_KEY);
    public static final ActionConfig IMPORT_WAYPOINT_BUNDLE = new ActionConfig(
            "importWaypointBundle", "halfmasa.gui.import").applyTranslationKey(WAYPOINT_KEY);
    public static final ActionConfig EXPORT_ALL_DIMENSIONS = new ActionConfig(
            "exportAllDimensions", "halfmasa.gui.export_text", "halfmasa.gui.export_file").applyTranslationKey(WAYPOINT_KEY);
    public static final ActionConfig EXPORT_CURRENT_DIMENSION = new ActionConfig(
            "exportCurrentDimension", "halfmasa.gui.export_text", "halfmasa.gui.export_file").applyTranslationKey(WAYPOINT_KEY);
    public static final ActionConfig EXPORT_CURRENT_SET = new ActionConfig(
            "exportCurrentWaypointSet", "halfmasa.gui.export_text", "halfmasa.gui.export_file").applyTranslationKey(WAYPOINT_KEY);
    public static final ActionConfig DEDUPE_WAYPOINTS = new ActionConfig(
            "dedupeWaypoints", "halfmasa.gui.merge_current", "halfmasa.gui.merge_all").applyTranslationKey(WAYPOINT_KEY);
    public static final ActionConfig WAYPOINT_HISTORY = new ActionConfig(
            "waypointHistory", "halfmasa.gui.undo", "halfmasa.gui.redo").applyTranslationKey(WAYPOINT_KEY);
    public static final ConfigBoolean WAYPOINT_SHARING_EXPANDED = new ConfigBoolean(
            "waypointSharingExpanded", false).apply(WAYPOINT_KEY);
    public static final ConfigGroupHeader WAYPOINT_SHARING_GROUP = new ConfigGroupHeader(
            "waypointSharingGroup", "halfmasa.config.waypoint", WAYPOINT_SHARING_EXPANDED);
    public static final List<IConfigBase> WAYPOINT = List.of(
            ENABLE_WORLD_BINDING,
            IMPORT_WAYPOINT_BUNDLE,
            EXPORT_ALL_DIMENSIONS,
            EXPORT_CURRENT_DIMENSION,
            EXPORT_CURRENT_SET,
            DEDUPE_WAYPOINTS,
            WAYPOINT_HISTORY,
            WAYPOINT_SHARING_EXPANDED);
    private static final List<IConfigBase> WAYPOINT_PERSISTED = List.of(
            ENABLE_WORLD_BINDING,
            WAYPOINT_SHARING_EXPANDED);

    private static final String CREATIVE_KEY = "halfmasa.config.creative";

    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed CREATIVE_SCROLL_SPEED = new ConfigBooleanHotkeyed(
            "creativeScrollSpeed", false, "").apply(CREATIVE_KEY);
    private static final ConfigBoolean CREATIVE_SCROLL_SPEED_EXPANDED = new ConfigBoolean(
            "creativeScrollSpeedExpanded", false).apply(CREATIVE_KEY);
    public static final ConfigBoolean CREATIVE_SCROLL_SPEED_REQUIRE_MODIFIER = new ConfigBoolean(
            "creativeScrollSpeedRequireModifier", true).apply(CREATIVE_KEY);
    public static final ConfigHotkey CREATIVE_SCROLL_SPEED_MODIFIER = new ConfigHotkey(
            "creativeScrollSpeedModifier", "LEFT_CONTROL", KeybindSettings.MODIFIER_INGAME).apply(CREATIVE_KEY);
    public static final ConfigDouble CREATIVE_SCROLL_SPEED_MIN = new ConfigDouble(
            "creativeScrollSpeedMin", 0.1D, 0.05D, 1.0D, true).apply(CREATIVE_KEY);
    public static final ConfigDouble CREATIVE_SCROLL_SPEED_MAX = new ConfigDouble(
            "creativeScrollSpeedMax", 4.0D, 1.0D, 20.0D, true).apply(CREATIVE_KEY);
    public static final ConfigDouble CREATIVE_SCROLL_SPEED_STEP = new ConfigDouble(
            "creativeScrollSpeedStep", 0.1D, 0.01D, 2.0D, true).apply(CREATIVE_KEY);
    public static final ConfigBoolean CREATIVE_SCROLL_SPEED_MESSAGE = new ConfigBoolean(
            "creativeScrollSpeedMessage", true).apply(CREATIVE_KEY);
    public static final ActionHotkey CREATIVE_SCROLL_SPEED_RESET = new ActionHotkey(
            "creativeScrollSpeedReset", "").applyTranslationKey(CREATIVE_KEY);
    private static final List<IConfigBase> CREATIVE_SCROLL_SPEED_CHILDREN = List.of(
            CREATIVE_SCROLL_SPEED_REQUIRE_MODIFIER, CREATIVE_SCROLL_SPEED_MODIFIER,
            CREATIVE_SCROLL_SPEED_MIN, CREATIVE_SCROLL_SPEED_MAX, CREATIVE_SCROLL_SPEED_STEP,
            CREATIVE_SCROLL_SPEED_MESSAGE, CREATIVE_SCROLL_SPEED_RESET);
    //#endif
    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed CREATIVE_SURVIVAL_REACH = new ConfigBooleanHotkeyed(
            "creativeSurvivalReach", false, "").apply(CREATIVE_KEY);
    //#endif
    public static final ConfigBooleanHotkeyed ENABLE_GIVE_FULL_INVENTORY = new ConfigBooleanHotkeyed(
            "enableGiveFullInventory", false, "").apply(CREATIVE_KEY);
    public static final ActionHotkey GIVE_FULL_INVENTORY = new ActionHotkey(
            "giveFullInventory", "G").applyTranslationKey(CREATIVE_KEY);
    public static final ConfigInteger BUNDLE_FILL = new ConfigInteger(
            "bundleFill", 1, 1, 100, true).apply(CREATIVE_KEY);
    public static final ConfigBooleanHotkeyed FILL_SAFETY = new ConfigBooleanHotkeyed(
            "fillSafety", true, "").apply(CREATIVE_KEY);
    public static final ConfigBoolean GIVE_FULL_INVENTORY_EXPANDED = new ConfigBoolean(
            "giveFullInventoryExpanded", false).apply(CREATIVE_KEY);
    public static final ConfigBooleanHotkeyed TRIAL_CREATIVE_TAB = new ConfigBooleanHotkeyed(
            "trialCreativeTab", false, "").apply(CREATIVE_KEY);
    public static final ConfigBooleanHotkeyed ITEM_SEARCH_HISTORY = new ConfigBooleanHotkeyed(
            "itemSearchHistory", false, "").apply(CREATIVE_KEY);
    public static final ConfigBoolean ITEM_SEARCH_HISTORY_EXPANDED = new ConfigBoolean(
            "itemSearchHistoryExpanded", false).apply(CREATIVE_KEY);
    public static final ConfigInteger ITEM_SEARCH_HISTORY_ROWS = new ConfigInteger(
            "itemSearchHistoryRows", 3, 1, 9, true).apply(CREATIVE_KEY);
    public static final ConfigBoolean ITEM_SEARCH_HISTORY_DURING_SEARCH = new ConfigBoolean(
            "itemSearchHistoryDuringSearch", false).apply(CREATIVE_KEY);
    private static final ConfigBoolean LEGACY_ITEM_MANAGER_SEARCH_HISTORY = new ConfigBoolean(
            "itemManagerSearchHistory", false).apply(CREATIVE_KEY);
    private static final List<IConfigBase> ITEM_SEARCH_HISTORY_CHILDREN = List.of(
            ITEM_SEARCH_HISTORY_ROWS,
            ITEM_SEARCH_HISTORY_DURING_SEARCH);
    public static final List<IConfigBase> CREATIVE = List.of(
    //#if MC >= 1.21.1
            CREATIVE_SCROLL_SPEED, CREATIVE_SCROLL_SPEED_EXPANDED,
            CREATIVE_SCROLL_SPEED_REQUIRE_MODIFIER, CREATIVE_SCROLL_SPEED_MODIFIER,
            CREATIVE_SCROLL_SPEED_MIN, CREATIVE_SCROLL_SPEED_MAX, CREATIVE_SCROLL_SPEED_STEP,
            CREATIVE_SCROLL_SPEED_MESSAGE, CREATIVE_SCROLL_SPEED_RESET,
    //#endif
            //#if MC >= 1.21.1
            CREATIVE_SURVIVAL_REACH,
            //#endif
            ENABLE_GIVE_FULL_INVENTORY,
            GIVE_FULL_INVENTORY,
            BUNDLE_FILL,
            FILL_SAFETY,
            GIVE_FULL_INVENTORY_EXPANDED,
            TRIAL_CREATIVE_TAB,
            ITEM_SEARCH_HISTORY,
            ITEM_SEARCH_HISTORY_ROWS,
            ITEM_SEARCH_HISTORY_DURING_SEARCH,
            ITEM_SEARCH_HISTORY_EXPANDED);

    private static final String PORTED_KEY = "halfmasa.config.ported";
    private static final KeybindSettings ANY_SCREEN_HOTKEY = KeybindSettings.create(
            KeybindSettings.Context.ANY, KeyAction.PRESS, false, true, false, true);
    public static final ConfigString CUSTOM_SAVES_PATH = new ConfigString(
            "customSavesPath",
            "").apply(PORTED_KEY);
    public static final ConfigStringList CUSTOM_SAVES_PATHS = new ConfigStringList(
            "customSavesPaths", ImmutableList.of()).apply(PORTED_KEY);
    //#if MC >= 1.21.1
    public static final ConfigBoolean BETTER_WORLD_SAVES = new ConfigBoolean(
            "betterWorldSaves", false).apply(PORTED_KEY);
    public static final ConfigBoolean WORLD_SAVE_DRAG = new ConfigBoolean(
            "worldSaveDrag", true).apply(PORTED_KEY);
    public static final ConfigBoolean WORLD_SAVE_CREATE_CHOOSE_PATH = new ConfigBoolean(
            "worldSaveCreateChoosePath", true).apply(PORTED_KEY);
    public static final ConfigBoolean WORLD_SAVE_CREATE_WITHOUT_JOIN = new ConfigBoolean(
            "worldSaveCreateWithoutJoin", false).apply(PORTED_KEY);
    public static final ConfigBoolean WORLD_SAVE_FOLDERS = new ConfigBoolean(
            "worldSaveFolders", true).apply(PORTED_KEY);
    public static final ConfigBoolean WORLD_SAVE_SHOW_PATHS = new ConfigBoolean(
            "worldSaveShowPaths", true).apply(PORTED_KEY);
    public static final ConfigBoolean WORLD_SAVE_FAVORITES = new ConfigBoolean(
            "worldSaveFavorites", false).apply(PORTED_KEY);

    private static boolean isWorldSaveManagementChild(IConfigBase config)
    {
        return config == CUSTOM_SAVES_PATHS || config == WORLD_SAVE_FOLDERS || config == WORLD_SAVE_SHOW_PATHS
                || config == WORLD_SAVE_FAVORITES || config == WORLD_SAVE_DRAG || config == KEEP_WORLD_SELECTION_ON_EMPTY
                || config == WORLD_SAVE_CREATE_CHOOSE_PATH || config == WORLD_SAVE_CREATE_WITHOUT_JOIN;
    }
    //#endif
    public static final ConfigBoolean KEEP_WORLD_SELECTION_ON_EMPTY = new ConfigBoolean(
            "keepWorldSelectionOnEmpty", false).apply(PORTED_KEY);
    /** Internal state used by the world-selection saves path switcher. */
    public static final ConfigString CUSTOM_SAVES_ACTIVE_PATH = new ConfigString(
            "activeCustomSavesPath", "").apply(PORTED_KEY);
    public static final ConfigInteger CUSTOM_SAVES_BUTTON_X = new ConfigInteger(
            "customSavesButtonX", -1, -1, 10000, true).apply(PORTED_KEY);
    public static final ConfigInteger CUSTOM_SAVES_BUTTON_Y = new ConfigInteger(
            "customSavesButtonY", -1, -1, 10000, true).apply(PORTED_KEY);
    public static final ConfigBoolean CUSTOM_SAVES_PATHS_EXPANDED = new ConfigBoolean(
            "customSavesPathsExpanded", false).apply(PORTED_KEY);
    private static final List<IConfigBase> CUSTOM_SAVES_INTERNAL = List.of(
            //#if MC >= 1.21.1
            CUSTOM_SAVES_PATHS_EXPANDED,
            //#endif
            CUSTOM_SAVES_ACTIVE_PATH,
            CUSTOM_SAVES_BUTTON_X,
            CUSTOM_SAVES_BUTTON_Y);
    public static final ConfigGroupHeader CUSTOM_SAVES_PATHS_GROUP = new ConfigGroupHeader(
            "customSavesPathsGroup", PORTED_KEY, CUSTOM_SAVES_PATHS_EXPANDED);
    public static final ConfigBooleanHotkeyed SCREENSHOT_TO_CLIPBOARD = new ConfigBooleanHotkeyed(
            "screenshotToClipboard", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed SKIP_RESOURCE_PACK_COMPATIBILITY_CHECK = new ConfigBooleanHotkeyed(
            "skipResourcePackCompatibilityCheck", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed ELYTRA_TIME_TOOLTIP = new ConfigBooleanHotkeyed(
            "elytraTimeTooltip", false, "").apply(PORTED_KEY);
    public static final ActionHotkey REPORT_ELYTRA_TIME = new ActionHotkey(
            "reportElytraTime", "").applyTranslationKey(PORTED_KEY);
    public static final ConfigBoolean NIGHT_VISION_FADE = new ConfigBoolean(
            "nightVisionFade", true).apply(PORTED_KEY);
    public static final ConfigInteger NIGHT_VISION_FADE_SECONDS = new ConfigInteger(
            "nightVisionFadeSeconds", 5, 0, 60, true).apply(PORTED_KEY);
    public static final ConfigBoolean NIGHT_VISION_FADE_EXPANDED = new ConfigBoolean(
            "nightVisionFadeExpanded", false).apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed BOAT_VIEW_360 = new ConfigBooleanHotkeyed(
            "boatView360", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed BOAT_ITEM_VIEW = new ConfigBooleanHotkeyed(
            "boatItemView", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed VOID_TRADING = new ConfigBooleanHotkeyed(
            "voidTrading", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed VOID_TRADING_EXPANDED = new ConfigBooleanHotkeyed(
            "voidTradingExpanded", false, "").apply(PORTED_KEY);
    public static final ConfigString VOID_TRADING_FAKE_PLAYER_NAMES = new ConfigString(
            "voidTradingFakePlayerNames", "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed VOID_TRADING_AUTO_DETECT_FAKE_PLAYERS = new ConfigBooleanHotkeyed(
            "voidTradingAutoDetectFakePlayers", false, "").apply(PORTED_KEY);
    public static final ConfigOptionList VOID_TRADING_RECOVERY_MODE = new ConfigOptionList(
            "voidTradingRecoveryMode", VoidTradeRecoveryMode.REJOIN).apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed VOID_TRADING_AUTO_TRADE = new ConfigBooleanHotkeyed(
            "voidTradingAutoTrade", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed VOID_TRADING_AUTO_OPEN = new ConfigBooleanHotkeyed(
            "voidTradingAutoOpen", false, "").apply(PORTED_KEY);
    public static final ConfigHotkey VOID_TRADING_AUTO_OPEN_CANCEL = new ConfigHotkey(
            "voidTradingAutoOpenCancel", "ESC", KeybindSettings.GUI).apply(PORTED_KEY);
    public static final ConfigString VOID_TRADING_TRADE_INDICES = new ConfigString(
            "voidTradingTradeIndices", "1").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed VOID_TRADING_TRADE_SPECIFIED_ITEMS = new ConfigBooleanHotkeyed(
            "voidTradingTradeSpecifiedItems", false, "").apply(PORTED_KEY);
    public static final ConfigStringList VOID_TRADING_TRADE_ITEMS = new ConfigStringList(
            "voidTradingTradeItems", ImmutableList.of()).apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed VOID_TRADING_AUTO_CLOSE = new ConfigBooleanHotkeyed(
            "voidTradingAutoClose", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed VOID_TRADING_DROP_TRADE_ITEMS = new ConfigBooleanHotkeyed(
            "voidTradingDropTradeItems", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed VOID_TRADING_AUTO_UNCRAFT_EMERALD_BLOCKS = new ConfigBooleanHotkeyed(
            "voidTradingAutoUncraftEmeraldBlocks", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed VOID_TRADING_QUICK_SHULKER = new ConfigBooleanHotkeyed(
            "voidTradingQuickShulker", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed LITEMATICA_AUTO_REFILL = new ConfigBooleanHotkeyed(
            "litematicaAutoRefill", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed LITEMATICA_REFILL_SILENT = new ConfigBooleanHotkeyed(
            "litematicaRefillSilent", false, "").apply(PORTED_KEY);
    public static final ConfigBoolean LITEMATICA_REFILL_EXPANDED = new ConfigBoolean(
            "litematicaRefillExpanded", false).apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed LITEMATICA_REFILL_ALLOW_FAKE = new ConfigBooleanHotkeyed(
            "litematicaRefillAllowFake", true, "").apply(PORTED_KEY);
    public static final ConfigInteger LITEMATICA_REFILL_AMOUNT = new ConfigInteger(
            "litematicaRefillAmount", 32, 0, 2304, true).apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed PRINTER_AUTO_REFILL = new ConfigBooleanHotkeyed(
            "printerAutoRefill", false, "").apply(PORTED_KEY);
    public static final ConfigBoolean PRINTER_REFILL_EXPANDED = new ConfigBoolean(
            "printerRefillExpanded", false).apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed PRINTER_REFILL_ALLOW_FAKE = new ConfigBooleanHotkeyed(
            "printerRefillAllowFake", true, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed PRINTER_REFILL_SILENT = new ConfigBooleanHotkeyed(
            "printerRefillSilent", false, "").apply(PORTED_KEY);
    public static final ConfigInteger PRINTER_REFILL_AMOUNT = new ConfigInteger(
            "printerRefillAmount", 32, 0, 2304, true).apply(PORTED_KEY);
    public static final List<IConfigBase> LITEMATICA_REFILL_CHILDREN = List.of(
            LITEMATICA_REFILL_ALLOW_FAKE, LITEMATICA_REFILL_AMOUNT, LITEMATICA_REFILL_SILENT);
    public static final List<IConfigBase> PRINTER_REFILL_CHILDREN = List.of(
            PRINTER_REFILL_ALLOW_FAKE, PRINTER_REFILL_AMOUNT, PRINTER_REFILL_SILENT);
    public static final List<IConfigBase> REFILL_EXTENSION_CONFIGS = Stream.of(
            List.of(LITEMATICA_AUTO_REFILL, LITEMATICA_REFILL_EXPANDED), LITEMATICA_REFILL_CHILDREN,
            List.of(PRINTER_AUTO_REFILL, PRINTER_REFILL_EXPANDED), PRINTER_REFILL_CHILDREN)
            .flatMap(list -> list.stream().map(config -> (IConfigBase) config)).toList();
    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed LITEMATICA_SAVE_FILTER = new ConfigBooleanHotkeyed(
            "litematicaSaveFilter", false, "").apply(PORTED_KEY);
    public static final ConfigBoolean LITEMATICA_SAVE_FILTER_EXPANDED = new ConfigBoolean(
            "litematicaSaveFilterExpanded", false).apply(PORTED_KEY);
    public static final ConfigOptionList LITEMATICA_SAVE_FILTER_MODE = new ConfigOptionList(
            "litematicaSaveFilterMode", SchematicBlockFilterMode.BLACKLIST).apply(PORTED_KEY);
    public static final ConfigStringList LITEMATICA_SAVE_WHITELIST = new ConfigStringList(
            "litematicaSaveWhitelist", ImmutableList.of()).apply(PORTED_KEY);
    public static final ConfigStringList LITEMATICA_SAVE_BLACKLIST = new ConfigStringList(
            "litematicaSaveBlacklist", ImmutableList.of()).apply(PORTED_KEY);
    public static final List<IConfigBase> LITEMATICA_SAVE_FILTER_CHILDREN = List.of(
            LITEMATICA_SAVE_FILTER_MODE, LITEMATICA_SAVE_WHITELIST, LITEMATICA_SAVE_BLACKLIST);
    public static final ConfigBooleanHotkeyed LITEMATICA_DELETE_FILTER = new ConfigBooleanHotkeyed(
            "litematicaDeleteFilter", false, "").apply(PORTED_KEY);
    public static final ConfigBoolean LITEMATICA_DELETE_FILTER_EXPANDED = new ConfigBoolean(
            "litematicaDeleteFilterExpanded", false).apply(PORTED_KEY);
    public static final ConfigOptionList LITEMATICA_DELETE_FILTER_MODE = new ConfigOptionList(
            "litematicaDeleteFilterMode", SchematicBlockFilterMode.BLACKLIST).apply(PORTED_KEY);
    public static final ConfigStringList LITEMATICA_DELETE_WHITELIST = new ConfigStringList(
            "litematicaDeleteWhitelist", ImmutableList.of()).apply(PORTED_KEY);
    public static final ConfigStringList LITEMATICA_DELETE_BLACKLIST = new ConfigStringList(
            "litematicaDeleteBlacklist", ImmutableList.of()).apply(PORTED_KEY);
    public static final List<IConfigBase> LITEMATICA_DELETE_FILTER_CHILDREN = List.of(
            LITEMATICA_DELETE_FILTER_MODE, LITEMATICA_DELETE_WHITELIST, LITEMATICA_DELETE_BLACKLIST);
    public static final ConfigBooleanHotkeyed LITEMATICA_PASTE_FILTER = new ConfigBooleanHotkeyed(
            "litematicaPasteFilter", false, "").apply(PORTED_KEY);
    public static final ConfigBoolean LITEMATICA_PASTE_FILTER_EXPANDED = new ConfigBoolean(
            "litematicaPasteFilterExpanded", false).apply(PORTED_KEY);
    public static final ConfigOptionList LITEMATICA_PASTE_FILTER_MODE = new ConfigOptionList(
            "litematicaPasteFilterMode", SchematicBlockFilterMode.BLACKLIST).apply(PORTED_KEY);
    public static final ConfigStringList LITEMATICA_PASTE_WHITELIST = new ConfigStringList(
            "litematicaPasteWhitelist", ImmutableList.of()).apply(PORTED_KEY);
    public static final ConfigStringList LITEMATICA_PASTE_BLACKLIST = new ConfigStringList(
            "litematicaPasteBlacklist", ImmutableList.of()).apply(PORTED_KEY);
    public static final List<IConfigBase> LITEMATICA_PASTE_FILTER_CHILDREN = List.of(
            LITEMATICA_PASTE_FILTER_MODE, LITEMATICA_PASTE_WHITELIST, LITEMATICA_PASTE_BLACKLIST);
    public static final List<IConfigBase> SCHEMATIC_FILTER_CONFIGS = Stream.of(
            List.of(LITEMATICA_SAVE_FILTER, LITEMATICA_SAVE_FILTER_EXPANDED), LITEMATICA_SAVE_FILTER_CHILDREN,
            List.of(LITEMATICA_DELETE_FILTER, LITEMATICA_DELETE_FILTER_EXPANDED), LITEMATICA_DELETE_FILTER_CHILDREN,
            List.of(LITEMATICA_PASTE_FILTER, LITEMATICA_PASTE_FILTER_EXPANDED), LITEMATICA_PASTE_FILTER_CHILDREN)
            .flatMap(list -> list.stream().map(config -> (IConfigBase) config)).toList();
    //#endif
    public static final ConfigBooleanHotkeyed CONFLUX_MAP_EXTENSIONS = new ConfigBooleanHotkeyed(
            "confluxMapExtensions", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed CONFLUX_MAP_EXTENSIONS_EXPANDED = new ConfigBooleanHotkeyed(
            "confluxMapExtensionsExpanded", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed CONFLUX_MAP_ALL_DIMENSIONS = new ConfigBooleanHotkeyed(
            "confluxMapAllDimensions", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed CONFLUX_MAP_PUBLIC_WAYPOINTS = new ConfigBooleanHotkeyed(
            "confluxMapPublicWaypoints", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed CONFLUX_MAP_SHOW_BOTH_WAYPOINTS = new ConfigBooleanHotkeyed(
            "confluxMapShowBothWaypoints", false, "").apply(PORTED_KEY);
    public static final ConfigOptionList CONFLUX_MAP_WAYPOINT_LIST_LAYOUT = new ConfigOptionList(
            "confluxMapWaypointListLayout", ConfluxMapWaypointListLayout.SIDE_BY_SIDE).apply(PORTED_KEY);
    //#if MC >= 1.21.1
    public static final ConfigOptionList CONFLUX_MAP_WAYPOINT_ORDER = new ConfigOptionList(
            "confluxMapWaypointOrder", ConfluxMapWaypointOrder.SERVER_FIRST).apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed CONFLUX_MAP_WAYPOINT_COMPACT = new ConfigBooleanHotkeyed(
            "confluxMapWaypointCompact", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed CONFLUX_MAP_WAYPOINT_DIMENSION = new ConfigBooleanHotkeyed(
            "confluxMapWaypointDimension", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed CONFLUX_MAP_WAYPOINT_DISTANCE = new ConfigBooleanHotkeyed(
            "confluxMapWaypointDistance", false, "").apply(PORTED_KEY);
    //#endif
    //#if MC >= 1.21.1
    public static final ConfigBoolean CONFLUX_MAP_REMEMBER_LIST = new ConfigBoolean(
            "confluxMapRememberList", true).apply(PORTED_KEY);
    public static final ConfigBoolean CONFLUX_MAP_QUICK_PUBLISH = new ConfigBoolean(
            "confluxMapQuickPublish", false).apply(PORTED_KEY);
    //#endif
    public static final ConfigBooleanHotkeyed CONFLUX_MAP_CLOSE_AFTER_TELEPORT = new ConfigBooleanHotkeyed(
            "confluxMapCloseAfterTeleport",
            //#if MC >= 1.21.1
            false,
            //#else
            //$$ true,
            //#endif
            "").apply(PORTED_KEY);
    public static final ConfigInteger CONFLUX_MAP_UNKNOWN_HEIGHT = new ConfigInteger(
            "confluxMapUnknownHeight", 128, -2048, 4096, true).apply(PORTED_KEY);
    public static final ActionHotkey CONFLUX_MAP_TEMPORARY_WAYPOINT = new ActionHotkey(
            "confluxMapTemporaryWaypoint", "").applyTranslationKey(PORTED_KEY);
    private static final List<IConfigBase> CONFLUX_MAP_CONFIGS = List.of(
            CONFLUX_MAP_EXTENSIONS,
            CONFLUX_MAP_EXTENSIONS_EXPANDED,
            CONFLUX_MAP_ALL_DIMENSIONS,
            CONFLUX_MAP_PUBLIC_WAYPOINTS,
            CONFLUX_MAP_SHOW_BOTH_WAYPOINTS,
            //#if MC >= 1.21.1
            CONFLUX_MAP_WAYPOINT_ORDER, CONFLUX_MAP_WAYPOINT_COMPACT,
            CONFLUX_MAP_WAYPOINT_DIMENSION, CONFLUX_MAP_WAYPOINT_DISTANCE,
            //#else
            //$$ CONFLUX_MAP_WAYPOINT_LIST_LAYOUT,
            //#endif
            //#if MC >= 1.21.1
            CONFLUX_MAP_QUICK_PUBLISH, CONFLUX_MAP_REMEMBER_LIST,
            //#endif
            CONFLUX_MAP_CLOSE_AFTER_TELEPORT,
            CONFLUX_MAP_UNKNOWN_HEIGHT,
            CONFLUX_MAP_TEMPORARY_WAYPOINT);

    private static final ConfigString LEGACY_VOID_TRADING_FAKE_PLAYER_PREFIX = new ConfigString(
            "voidTradingFakePlayerPrefix", "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed INVENTORY_MOVE = new ConfigBooleanHotkeyed(
            "inventoryMove", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed FAST_WORLD_LOADING_SCREEN = new ConfigBooleanHotkeyed(
            "fastWorldLoadingScreen", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed FAST_RESOURCE_PACK_LOADING_SCREEN = new ConfigBooleanHotkeyed(
            "fastResourcePackLoadingScreen", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed BETTER_SAVED_HOTBARS = new ConfigBooleanHotkeyed(
            "betterSavedHotbars", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed COOLDOWN_AUTO_ATTACK = new ConfigBooleanHotkeyed(
            "cooldownAutoAttack", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed DRAGGABLE_LISTS = new ConfigBooleanHotkeyed(
            "draggableLists", false, "").apply(PORTED_KEY);
    public static final ConfigOptionList DRAG_RESOURCE_MODE = new ConfigOptionList(
            "draggableResourcePackMode", DragMode.DISABLED).apply(PORTED_KEY);
    public static final ConfigOptionList DRAG_SERVER_MODE = new ConfigOptionList(
            "draggableServerMode", DragMode.DISABLED).apply(PORTED_KEY);
    public static final ConfigBoolean DRAG_HIDE_RESOURCE_ARROWS = new ConfigBoolean(
            "draggableHideResourcePackArrows", true).apply(PORTED_KEY);
    public static final ConfigBoolean DRAG_HIDE_SERVER_ARROWS = new ConfigBoolean(
            "draggableHideServerArrows", true).apply(PORTED_KEY);
    public static final ConfigBoolean DRAGGABLE_LISTS_EXPANDED = new ConfigBoolean(
            "draggableListsExpanded", false).apply(PORTED_KEY);
    public static final ConfigBoolean FAST_SCROLLING = new ConfigBoolean(
            "fastScrolling", false).apply(PORTED_KEY);
    public static final ConfigBoolean FAST_SCROLLING_PRIMARY_ENABLED = new ConfigBoolean(
            "fastScrollingPrimaryEnabled", true).apply(PORTED_KEY);
    public static final ConfigHotkey FAST_SCROLLING_PRIMARY_HOTKEY = new ConfigHotkey(
            "fastScrollingPrimaryHotkey", "LEFT_CONTROL", KeybindSettings.MODIFIER_GUI).apply(PORTED_KEY);
    public static final ConfigInteger FAST_SCROLLING_PRIMARY_MULTIPLIER = new ConfigInteger(
            "fastScrollingPrimaryMultiplier", 2, 1, 32, true).apply(PORTED_KEY);
    public static final ConfigBoolean FAST_SCROLLING_SECONDARY_ENABLED = new ConfigBoolean(
            "fastScrollingSecondaryEnabled", true).apply(PORTED_KEY);
    public static final ConfigHotkey FAST_SCROLLING_SECONDARY_HOTKEY = new ConfigHotkey(
            "fastScrollingSecondaryHotkey", "LEFT_CONTROL,LEFT_SHIFT", KeybindSettings.MODIFIER_GUI).apply(PORTED_KEY);
    public static final ConfigInteger FAST_SCROLLING_SECONDARY_MULTIPLIER = new ConfigInteger(
            "fastScrollingSecondaryMultiplier", 6, 1, 32, true).apply(PORTED_KEY);
    public static final ConfigBoolean FAST_SCROLLING_EXPANDED = new ConfigBoolean(
            "fastScrollingExpanded", false).apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed BRIDGING_ASSIST = new ConfigBooleanHotkeyed(
            "bridgingAssist", false, "").apply(PORTED_KEY);
    public static final ConfigInteger BRIDGING_MINIMUM_DISTANCE = new ConfigInteger(
            "bridgingMinimumDistance", 20, 0, 100, true).apply(PORTED_KEY);
    public static final ConfigBoolean BRIDGING_ONLY_WHEN_CROUCHING = new ConfigBoolean(
            "bridgingOnlyWhenCrouching", false).apply(PORTED_KEY);
    public static final ConfigOptionList BRIDGING_AXES = new ConfigOptionList(
            "bridgingAxes", BridgingAxisMode.BOTH).apply(PORTED_KEY);
    public static final ConfigOptionList BRIDGING_CROUCHING_AXES = new ConfigOptionList(
            "bridgingCrouchingAxes", BridgingAxisOverride.SAME_AS_DEFAULT).apply(PORTED_KEY);
    public static final ConfigInteger BRIDGING_PLACEMENT_DELAY = new ConfigInteger(
            "bridgingPlacementDelay", 4, 0, 20, true).apply(PORTED_KEY);
    public static final ConfigBoolean BRIDGING_SHOW_CROSSHAIR = new ConfigBoolean(
            "bridgingShowCrosshair", true).apply(PORTED_KEY);
    public static final ConfigBoolean BRIDGING_SHOW_OUTLINE = new ConfigBoolean(
            "bridgingShowOutline", true).apply(PORTED_KEY);
    public static final ConfigColor BRIDGING_OUTLINE_COLOR = new ConfigColor(
            "bridgingOutlineColor", "#66000000").apply(PORTED_KEY);
    public static final ConfigBoolean BRIDGING_SLAB_ASSIST = new ConfigBoolean(
            "bridgingSlabAssist", true).apply(PORTED_KEY);
    public static final ConfigBoolean BRIDGING_SKIP_TORCHES = new ConfigBoolean(
            "bridgingSkipTorches", true).apply(PORTED_KEY);
    public static final ConfigBoolean BRIDGING_REPLACE_NON_SOLID = new ConfigBoolean(
            "bridgingReplaceNonSolid", true).apply(PORTED_KEY);
    public static final ConfigOptionList BRIDGING_PERSPECTIVE = new ConfigOptionList(
            "bridgingPerspective", BridgingPerspectiveMode.AUTO).apply(PORTED_KEY);
    public static final ConfigDouble BRIDGING_SNAP_STRENGTH = new ConfigDouble(
            "bridgingSnapStrength", 1.0D, 0.0D, 1.0D, true).apply(PORTED_KEY);
    public static final ConfigOptionList BRIDGING_ADJACENCY = new ConfigOptionList(
            "bridgingAdjacency", BridgingAdjacencyMode.CORNERS).apply(PORTED_KEY);
    public static final ConfigBoolean BRIDGING_EXPANDED = new ConfigBoolean(
            "bridgingExpanded", false).apply(PORTED_KEY);
    //#if MC >= 1.21.1
    private static final String KEYBIND_SELECTION_KEY = "halfmasa.config.conflict_selection";
    //#else
    //$$ private static final String KEYBIND_SELECTION_KEY = PORTED_KEY;
    //#endif
    public static final ConfigBooleanHotkeyed KEYBIND_PIE_MENU = new ConfigBooleanHotkeyed(
            "keybindPieMenu", false, "").apply(KEYBIND_SELECTION_KEY);
    //#if MC >= 1.21.1
    public static final ConfigOptionList KEYBIND_SELECTION_LAYOUT = new ConfigOptionList(
            "keybindSelectionLayout", KeybindSelectionLayout.WHEEL).apply(KEYBIND_SELECTION_KEY);
    //#endif
    public static final ConfigBoolean TWEAKEROO_COLLAPSIBLE_CONFIG = new ConfigBoolean(
            "tweakerooCollapsibleConfig", false).apply(PORTED_KEY);
    public static final ConfigBoolean CUSTOM_CONFIG_GROUPS = new ConfigBoolean(
            "customConfigGroups", false).apply(PORTED_KEY);
    public static final ActionHotkey OPEN_CUSTOM_CONFIG_GROUPS = new ActionHotkey(
            "openCustomConfigGroups", "").applyTranslationKey(PORTED_KEY);
    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed MASA_FAVORITES = new ConfigBooleanHotkeyed(
            "masaFavorites", false, "").apply(PORTED_KEY);
    public static final ConfigBoolean MASA_FAVORITES_EXPANDED = new ConfigBoolean(
            "masaFavoritesExpanded", false).apply(PORTED_KEY);
    public static final ActionHotkey OPEN_MASA_FAVORITES = new ActionHotkey(
            "openMasaFavorites", "").applyTranslationKey(PORTED_KEY);
    public static final ConfigBoolean MASA_FAVORITES_SHOW_STARS = new ConfigBoolean(
            "masaFavoritesShowStars", true).apply(PORTED_KEY);
    public static final ConfigOptionList MASA_FAVORITES_POSITION = new ConfigOptionList(
            "masaFavoritesPosition", io.github.halfmasa.xaerobinding.favorites.MasaFavoritePosition.RIGHT).apply(PORTED_KEY);
    public static final ConfigInteger MASA_FAVORITES_STAR_SIZE = new ConfigInteger(
            "masaFavoritesStarSize", 20, 12, 22).apply(PORTED_KEY);
    public static final ConfigColor MASA_FAVORITES_STAR_COLOR = new ConfigColor(
            "masaFavoritesStarColor", "#FFFFD45E").apply(PORTED_KEY);
    public static final ConfigColor MASA_FAVORITES_EMPTY_STAR_COLOR = new ConfigColor(
            "masaFavoritesEmptyStarColor", "#FFCCCCCC").apply(PORTED_KEY);
    // Retain the old public field identity used by saved favorites; both fields refer to one option.
    @Deprecated public static final ConfigOptionList MASA_FAVORITES_LEFT = MASA_FAVORITES_POSITION;
    public static final ConfigBoolean MASA_FAVORITES_PIN = new ConfigBoolean(
            "masaFavoritesPin", true).apply(PORTED_KEY);
    public static final ConfigBoolean MASA_FAVORITES_GLOBAL_SEARCH = new ConfigBoolean(
            "masaFavoritesGlobalSearch", true).apply(PORTED_KEY);
    public static final ConfigBoolean MASA_FAVORITES_SOURCE_JUMP = new ConfigBoolean(
            "masaFavoritesSourceJump", true).apply(PORTED_KEY);
    public static final ConfigBoolean MASA_BETTER_SWITCHER = new ConfigBoolean(
            "masaBetterSwitcher", true).apply(PORTED_KEY);
    public static final ConfigBoolean MASA_BETTER_SWITCHER_EXPANDED = new ConfigBoolean(
            "masaBetterSwitcherExpanded", false).apply(PORTED_KEY);
    public static final ConfigBoolean MASA_SWITCHER_FAVORITES = new ConfigBoolean(
            "masaSwitcherFavorites", true).apply(PORTED_KEY);
    //#endif
    public static final ConfigBoolean CONFIG_GROUPING_EXPANDED = new ConfigBoolean(
            "configGroupingExpanded", false).apply(PORTED_KEY);
    public static final ConfigGroupHeader CONFIG_GROUPING_GROUP = new ConfigGroupHeader(
            "configGroupingGroup", PORTED_KEY, CONFIG_GROUPING_EXPANDED);
    public static final ConfigBoolean KEYBIND_WHEEL_EXPANDED = new ConfigBoolean(
            "keybindWheelExpanded", false).apply(KEYBIND_SELECTION_KEY);
    // Better Key Settings is available across the supported version matrix.
    public static final ConfigBoolean KEYMAP_DIRECT_REBIND = new ConfigBoolean(
            "keymapDirectRebind", false).apply(PORTED_KEY);
    public static final ConfigBoolean KEYMAP_RELEASE_CONFIRM = new ConfigBoolean(
            "keymapReleaseConfirm", false).apply(PORTED_KEY);
    //#if MC < 1.21.3
    //$$ public static final ConfigHotkey KEYMAP_CONFIRM_SETTING = new ConfigHotkey(
    //$$         "keymapConfirmSetting", "ENTER").apply(PORTED_KEY);
    //#endif
    public static final ConfigBoolean KEYMAP_SETTINGS_EXPANDED = new ConfigBoolean(
            "keymapSettingsExpanded", false).apply(PORTED_KEY);
    //#if MC >= 1.21.1
    public static final ConfigBoolean CLASSIC_PAUSE_MENU = new ConfigBoolean(
            "classicPauseMenu", false).apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed KEYMAP_SETTINGS_GROUP = new ConfigBooleanHotkeyed(
            "keymapSettingsGroup", true, "").apply(PORTED_KEY);
    public static final ConfigOptionList KEYMAP_BINDING_MODE = new ConfigOptionList(
            "keymapBindingMode", KeymapBindingMode.VIRTUAL).apply(PORTED_KEY);
    public static final ConfigOptionList KEYMAP_KEYBOARD_LAYOUT = new ConfigOptionList(
            "keymapKeyboardLayout", KeymapLayout.STANDARD).apply(PORTED_KEY);
    public static final ConfigInteger KEYMAP_BACKGROUND_TRANSPARENCY = new ConfigInteger(
            "keymapBackgroundTransparency", 31, 0, 100, true).apply(PORTED_KEY);
    //#else
    //$$ public static final ConfigGroupHeader KEYMAP_SETTINGS_GROUP = new ConfigGroupHeader(
    //$$         "keymapSettingsGroup", PORTED_KEY, KEYMAP_SETTINGS_EXPANDED);
    //#endif
    public static final ConfigInteger KEYBIND_REPEAT_COOLDOWN = new ConfigInteger(
            "keybindPieRepeatCooldown", 20, 0, 200, true).apply(KEYBIND_SELECTION_KEY);
    public static final ConfigInteger KEYBIND_SELECTION_COOLDOWN = new ConfigInteger(
            "keybindPieSelectionCooldown", 10, 0, 100, true).apply(KEYBIND_SELECTION_KEY);
    public static final ConfigBoolean KEYBIND_ATTACK_WORKAROUND = new ConfigBoolean(
            "keybindPieAttackWorkaround", true).apply(KEYBIND_SELECTION_KEY);
    public static final ConfigString KEYBIND_IGNORED_KEYS = new ConfigString(
            "keybindPieIgnoredKeys",
            //#if MC >= 1.21.1
            io.github.halfmasa.xaerobinding.feature.IgnoredKeySelection.DEFAULT_KEYS
            //#else
            //$$ "87,65,83,68,340"
            //#endif
            ).apply(KEYBIND_SELECTION_KEY);
    public static final ConfigBoolean KEYBIND_INVERT_IGNORED_KEYS = new ConfigBoolean(
            "keybindPieInvertIgnoredKeys", false).apply(KEYBIND_SELECTION_KEY);
    public static final ConfigInteger KEYBIND_CIRCLE_VERTICES = new ConfigInteger(
            "keybindPieCircleVertices", 60, 12, 360, true).apply(KEYBIND_SELECTION_KEY);
    //#if MC < 1.21.1
    //$$ public static final ConfigBoolean KEYBIND_BLEND = new ConfigBoolean(
    //$$         "keybindPieBlend", true).apply(KEYBIND_SELECTION_KEY);
    //#endif
    public static final ConfigBoolean KEYBIND_DARKEN_BACKGROUND = new ConfigBoolean(
            "keybindPieDarkenBackground", true).apply(KEYBIND_SELECTION_KEY);
    //#if MC < 1.21.1
    //$$ public static final ConfigBoolean KEYBIND_BLUR_BACKGROUND = new ConfigBoolean(
    //$$         "keybindPieBlurBackground", true).apply(KEYBIND_SELECTION_KEY);
    //$$ public static final ConfigBoolean KEYBIND_LABEL_SHADOW = new ConfigBoolean(
    //$$         "keybindPieLabelShadow", false).apply(KEYBIND_SELECTION_KEY);
    //#endif
    public static final ConfigDouble KEYBIND_EXPANSION = new ConfigDouble(
            "keybindPieExpansion", 1.15D, 1.0D, 2.0D, true).apply(KEYBIND_SELECTION_KEY);
    //#if MC < 1.21.1
    //$$ public static final ConfigInteger KEYBIND_MARGIN = new ConfigInteger(
    //$$         "keybindPieMargin", 0, 0, 200, true).apply(KEYBIND_SELECTION_KEY);
    //$$ public static final ConfigInteger KEYBIND_LABEL_INSET = new ConfigInteger(
    //$$         "keybindPieLabelInset", 6, 0, 50, true).apply(KEYBIND_SELECTION_KEY);
    //#endif
    public static final ConfigDouble KEYBIND_SCALE = new ConfigDouble(
            "keybindPieScale", 0.6D, 0.2D, 1.0D, true).apply(KEYBIND_SELECTION_KEY);
    public static final ConfigDouble KEYBIND_CANCEL_ZONE = new ConfigDouble(
            "keybindPieCancelZone", 0.25D, 0.0D, 0.9D, true).apply(KEYBIND_SELECTION_KEY);
    public static final ConfigColor KEYBIND_MENU_COLOR = new ConfigColor(
            "keybindPieMenuColor", "#404040").apply(KEYBIND_SELECTION_KEY);
    public static final ConfigColor KEYBIND_SELECTED_COLOR = new ConfigColor(
            "keybindPieSelectedColor", "#FFFFFF").apply(KEYBIND_SELECTION_KEY);
    public static final ConfigColor KEYBIND_HIGHLIGHT_COLOR = new ConfigColor(
            "keybindPieHighlightColor", "#EED202").apply(KEYBIND_SELECTION_KEY);
    public static final ConfigInteger KEYBIND_ALTERNATE_LIGHTEN = new ConfigInteger(
            "keybindPieAlternateLighten", 25, 0, 127, true).apply(KEYBIND_SELECTION_KEY);
    public static final ConfigInteger KEYBIND_ALPHA = new ConfigInteger(
            "keybindPieAlpha", 144, 0, 255, true).apply(KEYBIND_SELECTION_KEY);
    public static final ConfigBoolean KEYBIND_GRADATION = new ConfigBoolean(
            "keybindPieGradation", true).apply(KEYBIND_SELECTION_KEY);
    public static final ConfigBoolean KEYBIND_ANIMATE = new ConfigBoolean(
            "keybindPieAnimate", true).apply(KEYBIND_SELECTION_KEY);
    public static final ActionHotkey OPEN_KEYBIND_EDITOR = new ActionHotkey(
            "openKeybindPieEditor", "").applyTranslationKey(KEYBIND_SELECTION_KEY);
    public static final ActionHotkey RELOAD_KEYBIND_DATA = new ActionHotkey(
            "reloadKeybindPieData", "").applyTranslationKey(KEYBIND_SELECTION_KEY);
    public static final ActionHotkey OPEN_KEYMAP_BROWSER = new ActionHotkey(
            "openKeymapBrowser", "").applyTranslationKey(PORTED_KEY);
    //#if MC >= 1.21.1
    public static final ConfigBoolean KEEP_CONFIG_POSITION_EXPANDED = new ConfigBoolean(
            "keepConfigPositionExpanded", false).apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed KEEP_CONFIG_SEARCH_POSITION = new ConfigBooleanHotkeyed(
            "keepConfigSearchPosition", true, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed KEEP_CONFIG_SELECTED_TAB = new ConfigBooleanHotkeyed(
            "keepConfigSelectedTab", true, "").apply(PORTED_KEY);
    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed KEEP_CREATIVE_SCREEN_POSITION = new ConfigBooleanHotkeyed(
            "keepCreativeScreenPosition", false, "").apply(PORTED_KEY);
    //#endif
    public static final List<IConfigBase> KEEP_CONFIG_POSITION_CHILDREN = List.of(
            KEEP_CONFIG_SEARCH_POSITION, KEEP_CONFIG_SELECTED_TAB
            //#if MC >= 1.21.1
            , KEEP_CREATIVE_SCREEN_POSITION
            //#endif
            );
    //#endif
    public static final ConfigBooleanHotkeyed CLICK_AND_SEND = new ConfigBooleanHotkeyed(
            "clickAndSend", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed CJK_LATIN_SPACING = new ConfigBooleanHotkeyed(
            "cjkLatinSpacing", false, "").apply(PORTED_KEY);
    public static final ConfigBoolean CJK_LATIN_SPACING_TRANSLATIONS = new ConfigBoolean(
            "cjkLatinSpacingTranslations", true).apply(PORTED_KEY);
    public static final ConfigBoolean CJK_LATIN_SPACING_SIGNS = new ConfigBoolean(
            "cjkLatinSpacingSigns", true).apply(PORTED_KEY);
    public static final ConfigBoolean CJK_LATIN_SPACING_BOOKS = new ConfigBoolean(
            "cjkLatinSpacingBooks", true).apply(PORTED_KEY);
    public static final ConfigBoolean CJK_LATIN_SPACING_EXPANDED = new ConfigBoolean(
            "cjkLatinSpacingExpanded", false).apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed MAP_IN_SLOT = new ConfigBooleanHotkeyed(
            "mapInSlot", false, "").apply(PORTED_KEY);
    public static final ConfigBoolean MAP_IN_HOTBAR = new ConfigBoolean(
            "mapInHotbar", true).apply(PORTED_KEY);
    public static final ConfigBoolean MAP_IN_INVENTORY = new ConfigBoolean(
            "mapInInventory", true).apply(PORTED_KEY);
    public static final ConfigBoolean MAP_IN_SLOT_EXPANDED = new ConfigBoolean(
            "mapInSlotExpanded", false).apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed SERVER_ICON_CACHE = new ConfigBooleanHotkeyed(
            "serverIconCache", true, "").apply(PORTED_KEY);
    public static final ConfigOptionList SERVER_ICON_MATCH_MODE = new ConfigOptionList(
            "serverIconMatchMode", ServerIconMatchMode.NAME_AND_IP).apply(PORTED_KEY);
    public static final ConfigInteger SERVER_ICON_CACHE_LIMIT = new ConfigInteger(
            "serverIconCacheLimit", 256, 16, 2048, true).apply(PORTED_KEY);
    public static final ActionHotkey CLEAR_SERVER_ICON_CACHE = new ActionHotkey(
            "clearServerIconCache", "").applyTranslationKey(PORTED_KEY);
    public static final ConfigBooleanHotkeyed TOAST_KILLER = new ConfigBooleanHotkeyed(
            "toastKiller", false, "").apply(PORTED_KEY);
    public static final ConfigBooleanHotkeyed SERVER_PINGER_FIX = new ConfigBooleanHotkeyed(
            "serverPingerFix", false, "").apply(PORTED_KEY);
    public static final ExpandableImeConfig CONTINGAME_IME = new ExpandableImeConfig(
            "contingameIme", false, "HOME", PORTED_KEY);
    public static final ConfigBoolean IME_SETTINGS_EXPANDED = new ConfigBoolean(
            "contingameImeSettingsExpanded", false).apply(PORTED_KEY);
    public static final ConfigBoolean IME_DISABLE_IN_COMMAND_MODE = new ConfigBoolean(
            "imeDisableInCommandMode", false).apply(PORTED_KEY);
    public static final ConfigBoolean IME_AUTO_REPLACE_SLASH = new ConfigBoolean(
            "imeAutoReplaceSlash", true).apply(PORTED_KEY);
    public static final ConfigStringList IME_SLASH_CHARACTERS = new ConfigStringList(
            "imeSlashCharacters", ImmutableList.of("、")).apply(PORTED_KEY);
    //#if MC >= 26.1
    public static final ConfigBoolean IME_STATUS_INDICATOR = new ConfigBoolean(
            "imeStatusIndicator", true).apply(PORTED_KEY);
    public static final ConfigOptionList IME_RENDER_STYLE = new ConfigOptionList(
            "imeRenderStyle", ImeStyle.VANILLA).apply(PORTED_KEY);
    public static final ConfigBoolean IME_HIDE_VANILLA_PREEDIT = new ConfigBoolean(
            "imeHideVanillaPreedit", false).apply(PORTED_KEY);
    //#endif
    public static final ConfigBooleanHotkeyed CONDENSED_CREATIVE = new ConfigBooleanHotkeyed(
            "condensedCreative", false, "").apply(PORTED_KEY);
    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed KEEP_SCREEN_POSITION = new ConfigBooleanHotkeyed(
            "keepScreenPosition", false, "").apply(PORTED_KEY);
    /** Compatibility alias; only register this configuration object once. */
    @Deprecated
    public static final ConfigBooleanHotkeyed KEEP_MOD_MENU_SCROLL = KEEP_SCREEN_POSITION;
    //#else
    //$$ public static final ConfigBooleanHotkeyed KEEP_MOD_MENU_SCROLL = new ConfigBooleanHotkeyed(
    //$$         "keepModMenuScroll", false, "").apply(PORTED_KEY);
    //#endif
    public static final ConfigBooleanHotkeyed ITEM_MANAGER_RECIPE_HISTORY = new ConfigBooleanHotkeyed(
            "itemManagerRecipeHistory", false, "").apply(PORTED_KEY);
    public static final ConfigBoolean ITEM_MANAGER_RECIPE_HISTORY_EXPANDED = new ConfigBoolean(
            "itemManagerRecipeHistoryExpanded", false).apply(PORTED_KEY);
    public static final ConfigInteger ITEM_MANAGER_RECIPE_HISTORY_ROWS = new ConfigInteger(
            "itemManagerRecipeHistoryRows", 3, 1, 9, true).apply(PORTED_KEY);
    public static final ConfigOptionList ITEM_MANAGER_RECIPE_HISTORY_POSITION = new ConfigOptionList(
            "itemManagerRecipeHistoryPosition", ItemManagerHistoryPosition.BOTTOM_RIGHT).apply(PORTED_KEY);
    public static final ActionHotkey CYCLE_ITEM_MANAGER_RECIPE_HISTORY_POSITION = new ActionHotkey(
            "cycleItemManagerRecipeHistoryPosition", "", ANY_SCREEN_HOTKEY).applyTranslationKey(PORTED_KEY);
    public static final ConfigBoolean CONDENSED_CREATIVE_EXPANDED = new ConfigBoolean(
            "condensedCreativeExpanded", false).apply(PORTED_KEY);
    //#if MC >= 1.21.1
    public static final ConfigOptionList CONDENSED_CREATIVE_GROUPING = new ConfigOptionList(
            "condensedCreativeGrouping", CondensedCreativeGrouping.DEFAULT).apply(PORTED_KEY);
    public static final ConfigBoolean CONDENSED_CREATIVE_KEEP_EXPANDED = new ConfigBoolean(
            "condensedCreativeKeepExpanded", true).apply(PORTED_KEY);
    //#endif
    public static final ConfigBoolean CONDENSED_CREATIVE_ENCHANTED_BOOKS = new ConfigBoolean(
            "condensedCreativeEnchantedBooks", true).apply(PORTED_KEY);
    public static final ConfigBoolean CONDENSED_CREATIVE_TIPPED_ARROWS = new ConfigBoolean(
            "condensedCreativeTippedArrows", true).apply(PORTED_KEY);
    public static final ConfigBoolean CONDENSED_CREATIVE_POTIONS = new ConfigBoolean(
            "condensedCreativePotions", true).apply(PORTED_KEY);
    public static final ConfigBoolean CONDENSED_CREATIVE_ROTATING_PREVIEW = new ConfigBoolean(
            //#if MC >= 1.21.1
            "condensedCreativeRotatingPreview", false).apply(PORTED_KEY);
            //#else
            //$$ "condensedCreativeRotatingPreview", true).apply(PORTED_KEY);
            //#endif
    public static final ConfigBoolean CONDENSED_CREATIVE_BACKGROUND = new ConfigBoolean(
            //#if MC >= 1.21.1
            "condensedCreativeBackground", false).apply(PORTED_KEY);
            //#else
            //$$ "condensedCreativeBackground", true).apply(PORTED_KEY);
            //#endif
    public static final ConfigBoolean CONDENSED_CREATIVE_BORDER = new ConfigBoolean(
            "condensedCreativeBorder", true).apply(PORTED_KEY);
    public static final ConfigColor CONDENSED_CREATIVE_BORDER_COLOR = new ConfigColor(
            "condensedCreativeBorderColor", "#C03EABF7").apply(PORTED_KEY);
    public static final ConfigBoolean CONDENSED_CREATIVE_TOOLTIP = new ConfigBoolean(
            "condensedCreativeTooltip", true).apply(PORTED_KEY);
    private static final List<IConfigBase> CONDENSED_CREATIVE_CHILDREN = List.of(
            //#if MC >= 1.21.1
            CONDENSED_CREATIVE_GROUPING,
            CONDENSED_CREATIVE_KEEP_EXPANDED,
            //#endif
            CONDENSED_CREATIVE_ENCHANTED_BOOKS,
            CONDENSED_CREATIVE_TIPPED_ARROWS,
            CONDENSED_CREATIVE_POTIONS,
            CONDENSED_CREATIVE_ROTATING_PREVIEW,
            CONDENSED_CREATIVE_BACKGROUND,
            CONDENSED_CREATIVE_BORDER,
            CONDENSED_CREATIVE_BORDER_COLOR,
            CONDENSED_CREATIVE_TOOLTIP);
    private static final List<IConfigBase> ITEM_MANAGER_RECIPE_HISTORY_CHILDREN = List.of(
            ITEM_MANAGER_RECIPE_HISTORY_ROWS,
            ITEM_MANAGER_RECIPE_HISTORY_POSITION,
            CYCLE_ITEM_MANAGER_RECIPE_HISTORY_POSITION);
    private static final List<IConfigBase> ITEM_MANAGER_RECIPE_HISTORY_CONFIGS = List.of(
            ITEM_MANAGER_RECIPE_HISTORY,
            ITEM_MANAGER_RECIPE_HISTORY_ROWS,
            ITEM_MANAGER_RECIPE_HISTORY_POSITION,
            CYCLE_ITEM_MANAGER_RECIPE_HISTORY_POSITION,
            ITEM_MANAGER_RECIPE_HISTORY_EXPANDED);

    private static final List<IConfigBase> KEYBIND_PIE_SETTINGS = List.of(
            //#if MC >= 1.21.1
            KEYBIND_SELECTION_LAYOUT,
            //#endif
            KEYBIND_REPEAT_COOLDOWN,
            KEYBIND_SELECTION_COOLDOWN,
            KEYBIND_ATTACK_WORKAROUND,
            KEYBIND_IGNORED_KEYS,
            KEYBIND_INVERT_IGNORED_KEYS,
            KEYBIND_CIRCLE_VERTICES,
            //#if MC < 1.21.1
            //$$ KEYBIND_BLEND,
            //#endif
            KEYBIND_DARKEN_BACKGROUND,
            //#if MC < 1.21.1
            //$$ KEYBIND_BLUR_BACKGROUND,
            //$$ KEYBIND_LABEL_SHADOW,
            //#endif
            KEYBIND_EXPANSION,
            //#if MC < 1.21.1
            //$$ KEYBIND_MARGIN,
            //$$ KEYBIND_LABEL_INSET,
            //#endif
            KEYBIND_SCALE,
            KEYBIND_CANCEL_ZONE,
            KEYBIND_MENU_COLOR,
            KEYBIND_SELECTED_COLOR,
            KEYBIND_HIGHLIGHT_COLOR,
            KEYBIND_ALTERNATE_LIGHTEN,
            KEYBIND_ALPHA,
            KEYBIND_GRADATION,
            KEYBIND_ANIMATE);
    private static final List<IConfigBase> KEYMAP_SETTINGS_CHILDREN = List.of(
            //#if MC >= 1.21.1
            OPEN_KEYMAP_BROWSER, KEYMAP_BINDING_MODE, KEYMAP_KEYBOARD_LAYOUT, KEYMAP_BACKGROUND_TRANSPARENCY);
            //#else
            //$$ OPEN_KEYMAP_BROWSER,
            //$$ KEYMAP_DIRECT_REBIND,
            //$$ KEYMAP_RELEASE_CONFIRM,
            //$$ KEYMAP_CONFIRM_SETTING,
            //$$ OPEN_KEYBIND_EDITOR,
            //$$ RELOAD_KEYBIND_DATA);
            //#endif
    //#if MC >= 1.21.1
    private static final List<IConfigBase> MASA_FAVORITES_CHILDREN = List.of(
            OPEN_MASA_FAVORITES, MASA_FAVORITES_SHOW_STARS, MASA_FAVORITES_POSITION,
            MASA_FAVORITES_STAR_SIZE, MASA_FAVORITES_STAR_COLOR, MASA_FAVORITES_EMPTY_STAR_COLOR,
            MASA_FAVORITES_PIN, MASA_FAVORITES_GLOBAL_SEARCH, MASA_FAVORITES_SOURCE_JUMP, MASA_BETTER_SWITCHER);
    private static final List<IConfigBase> MASA_SWITCHER_CHILDREN = List.of(MASA_SWITCHER_FAVORITES);
    //#endif
    private static final List<IConfigBase> CONFIG_GROUPING_CHILDREN = List.of(
            TWEAKEROO_COLLAPSIBLE_CONFIG,
            CUSTOM_CONFIG_GROUPS,
            OPEN_CUSTOM_CONFIG_GROUPS);
    private static final List<IConfigBase> IME_CHILDREN = List.of(
            IME_DISABLE_IN_COMMAND_MODE,
            IME_AUTO_REPLACE_SLASH,
            IME_SLASH_CHARACTERS
//#if MC >= 26.1
            , IME_STATUS_INDICATOR
            , IME_RENDER_STYLE
            , IME_HIDE_VANILLA_PREEDIT
//#endif
            );
    private static final List<IConfigBase> FAST_SCROLLING_CHILDREN = List.of(
            FAST_SCROLLING_PRIMARY_ENABLED,
            FAST_SCROLLING_PRIMARY_HOTKEY,
            FAST_SCROLLING_PRIMARY_MULTIPLIER,
            FAST_SCROLLING_SECONDARY_ENABLED,
            FAST_SCROLLING_SECONDARY_HOTKEY,
            FAST_SCROLLING_SECONDARY_MULTIPLIER);
    private static final List<IConfigBase> CJK_LATIN_SPACING_CHILDREN = List.of(
            CJK_LATIN_SPACING_TRANSLATIONS,
            CJK_LATIN_SPACING_SIGNS,
            CJK_LATIN_SPACING_BOOKS);
    private static final List<IConfigBase> BRIDGING_CHILDREN = List.of(
            BRIDGING_MINIMUM_DISTANCE,
            BRIDGING_ONLY_WHEN_CROUCHING,
            BRIDGING_AXES,
            BRIDGING_CROUCHING_AXES,
            BRIDGING_PLACEMENT_DELAY,
            BRIDGING_SHOW_CROSSHAIR,
            BRIDGING_SHOW_OUTLINE,
            BRIDGING_OUTLINE_COLOR,
            BRIDGING_SLAB_ASSIST,
            BRIDGING_SKIP_TORCHES,
            BRIDGING_REPLACE_NON_SOLID,
            BRIDGING_PERSPECTIVE,
            BRIDGING_SNAP_STRENGTH,
            BRIDGING_ADJACENCY);
    private static final List<IConfigBase> PLANT_CENTERING_CHILDREN = PlantCenteringConfigs.CHILDREN;
    private static final List<IConfigBase> SAVES_RELATED_CONFIGS = List.of(
            ENABLE_WORLD_BINDING,
            //#if MC >= 1.21.1
            BETTER_WORLD_SAVES,
            //#endif
            CUSTOM_SAVES_PATHS,
            //#if MC >= 1.21.1
            WORLD_SAVE_FOLDERS, WORLD_SAVE_SHOW_PATHS, WORLD_SAVE_FAVORITES, WORLD_SAVE_DRAG,
            WORLD_SAVE_CREATE_CHOOSE_PATH, WORLD_SAVE_CREATE_WITHOUT_JOIN,
            //#endif
            KEEP_WORLD_SELECTION_ON_EMPTY);
    private static final List<IConfigBase> RECORD_RELATED_CONFIGS = Stream.of(
            List.of(ITEM_SEARCH_HISTORY),
            ITEM_SEARCH_HISTORY_CHILDREN,
            List.of(ITEM_MANAGER_RECIPE_HISTORY),
            ITEM_MANAGER_RECIPE_HISTORY_CHILDREN,
            List.of(BETTER_SAVED_HOTBARS, KEEP_MOD_MENU_SCROLL)
    //#if MC >= 1.21.1
            , KEEP_CONFIG_POSITION_CHILDREN
    //#endif
            )
            .flatMap(list -> list.stream().map(config -> (IConfigBase) config))
            .toList();

    public static final List<IConfigBase> PORTED = Stream.of(List.of(
            //#if MC >= 1.21.1
            BETTER_WORLD_SAVES,
            //#endif
            CUSTOM_SAVES_PATHS,
            //#if MC >= 1.21.1
            WORLD_SAVE_FOLDERS, WORLD_SAVE_SHOW_PATHS, WORLD_SAVE_FAVORITES, WORLD_SAVE_DRAG,
            WORLD_SAVE_CREATE_CHOOSE_PATH, WORLD_SAVE_CREATE_WITHOUT_JOIN,
            //#endif
            KEEP_WORLD_SELECTION_ON_EMPTY,
            SCREENSHOT_TO_CLIPBOARD,
            SKIP_RESOURCE_PACK_COMPATIBILITY_CHECK,
            ELYTRA_TIME_TOOLTIP,
            REPORT_ELYTRA_TIME,
            NIGHT_VISION_FADE,
            NIGHT_VISION_FADE_SECONDS,
            NIGHT_VISION_FADE_EXPANDED,
            BOAT_VIEW_360,
            BOAT_ITEM_VIEW,
            VOID_TRADING,
            VOID_TRADING_EXPANDED,
            VOID_TRADING_FAKE_PLAYER_NAMES,
            VOID_TRADING_AUTO_DETECT_FAKE_PLAYERS,
            VOID_TRADING_RECOVERY_MODE,
            VOID_TRADING_AUTO_TRADE,
            VOID_TRADING_AUTO_OPEN,
            VOID_TRADING_AUTO_OPEN_CANCEL,
            VOID_TRADING_TRADE_INDICES,
            VOID_TRADING_TRADE_SPECIFIED_ITEMS,
            VOID_TRADING_TRADE_ITEMS,
            VOID_TRADING_AUTO_CLOSE,
            VOID_TRADING_DROP_TRADE_ITEMS,
            VOID_TRADING_AUTO_UNCRAFT_EMERALD_BLOCKS,
            VOID_TRADING_QUICK_SHULKER,
            INVENTORY_MOVE,
            FAST_WORLD_LOADING_SCREEN,
            FAST_RESOURCE_PACK_LOADING_SCREEN,
            BETTER_SAVED_HOTBARS,
            COOLDOWN_AUTO_ATTACK,
            DRAGGABLE_LISTS,
            DRAG_RESOURCE_MODE,
            DRAG_SERVER_MODE,
            DRAG_HIDE_RESOURCE_ARROWS,
            DRAG_HIDE_SERVER_ARROWS,
            DRAGGABLE_LISTS_EXPANDED,
            FAST_SCROLLING,
            FAST_SCROLLING_EXPANDED),
            FAST_SCROLLING_CHILDREN,
            List.of(
            PlantCenteringConfigs.CENTER_PLANT_MODELS,
            PlantCenteringConfigs.CENTER_PLANT_MODELS_EXPANDED),
            PLANT_CENTERING_CHILDREN,
            List.of(
            BRIDGING_ASSIST,
            BRIDGING_EXPANDED),
            BRIDGING_CHILDREN,
            List.of(
            KEYBIND_PIE_MENU,
            KEYBIND_WHEEL_EXPANDED),
            KEYBIND_PIE_SETTINGS,
            List.of(KEYMAP_SETTINGS_GROUP, KEYMAP_SETTINGS_EXPANDED),
            KEYMAP_SETTINGS_CHILDREN,
            List.of(
            CONFIG_GROUPING_GROUP,
            CONFIG_GROUPING_EXPANDED),
            CONFIG_GROUPING_CHILDREN,
            //#if MC >= 1.21.1
            List.of(MASA_FAVORITES, MASA_FAVORITES_EXPANDED),
            MASA_FAVORITES_CHILDREN,
            List.of(MASA_BETTER_SWITCHER_EXPANDED),
            MASA_SWITCHER_CHILDREN,
            //#endif

            List.of(
            CLICK_AND_SEND,
            CJK_LATIN_SPACING,
            CJK_LATIN_SPACING_EXPANDED),
            CJK_LATIN_SPACING_CHILDREN,
            List.of(
            MAP_IN_SLOT,
            MAP_IN_HOTBAR,
            MAP_IN_INVENTORY,
            MAP_IN_SLOT_EXPANDED,
            SERVER_ICON_CACHE,
            SERVER_ICON_MATCH_MODE,
            SERVER_ICON_CACHE_LIMIT,
            CLEAR_SERVER_ICON_CACHE,
            TOAST_KILLER,
            SERVER_PINGER_FIX,
            CONTINGAME_IME,
            IME_SETTINGS_EXPANDED,
            CONDENSED_CREATIVE,
            KEEP_MOD_MENU_SCROLL,
            CONDENSED_CREATIVE_EXPANDED,
            ITEM_SEARCH_HISTORY,
            ITEM_SEARCH_HISTORY_EXPANDED),
            IME_CHILDREN,
            CONDENSED_CREATIVE_CHILDREN,
            ITEM_SEARCH_HISTORY_CHILDREN,
            List.of(
            ENABLE_GIVE_FULL_INVENTORY,
            GIVE_FULL_INVENTORY,
            BUNDLE_FILL,
            FILL_SAFETY,
            GIVE_FULL_INVENTORY_EXPANDED)
    //#if MC >= 1.21.1
            , List.of(KEEP_CONFIG_POSITION_EXPANDED, CLASSIC_PAUSE_MENU), KEEP_CONFIG_POSITION_CHILDREN
    //#endif
            )
            .flatMap(list -> list.stream().map(config -> (IConfigBase) config))
            .toList();

    private static boolean customSavesActivePathPersisted;

    private static final String CLIENT_KEY = "halfmasa.config.client";
    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed TREASURE_MAP_COORDINATES = new ConfigBooleanHotkeyed("treasureMapCoordinates", false, "").apply(CLIENT_KEY);
    public static final ConfigBoolean TREASURE_MAP_EXPANDED = new ConfigBoolean("treasureMapExpanded", false).apply(CLIENT_KEY);
    public static final ConfigBoolean TREASURE_MAP_TOOLTIP = new ConfigBoolean("treasureMapTooltip", true).apply(CLIENT_KEY);
    public static final ConfigBoolean TREASURE_MAP_AVOID_MINIHUD = new ConfigBoolean(
            "treasureMapAvoidMinihud", true).apply(CLIENT_KEY);
    public static final ConfigBoolean TREASURE_MAP_HUD = new ConfigBoolean("treasureMapHud", true).apply(CLIENT_KEY);
    public static final ConfigBoolean TREASURE_MAP_DISTANCE = new ConfigBoolean("treasureMapDistance", true).apply(CLIENT_KEY);
    public static final ConfigBoolean TREASURE_MAP_DIRECTION = new ConfigBoolean("treasureMapDirection", false).apply(CLIENT_KEY);
    public static final ConfigBoolean TREASURE_MAP_ACCURACY = new ConfigBoolean("treasureMapAccuracy", true).apply(CLIENT_KEY);
    public static final ConfigBoolean TREASURE_MAP_EXPLORER = new ConfigBoolean("treasureMapExplorer", true).apply(CLIENT_KEY);
    public static final ConfigStringList TREASURE_MAP_CUSTOM_TYPES = new ConfigStringList("treasureMapCustomTypes", ImmutableList.of()).apply(CLIENT_KEY);
    public static final ConfigInteger TREASURE_MAP_HUD_X = new ConfigInteger("treasureMapHudX", 5, 0, 4096, true).apply(CLIENT_KEY);
    public static final ConfigInteger TREASURE_MAP_HUD_Y = new ConfigInteger("treasureMapHudY", 5, 0, 4096, true).apply(CLIENT_KEY);
    public static final ConfigDouble TREASURE_MAP_HUD_SCALE = new ConfigDouble("treasureMapHudScale", 1.0D, 0.5D, 3.0D, true).apply(CLIENT_KEY);
    public static final ConfigInteger TREASURE_MAP_HUD_COLOR = new ConfigInteger("treasureMapHudColor", 16777215, 0, 16777215, false).apply(CLIENT_KEY);
    public static final ActionHotkey TREASURE_MAP_COPY = new ActionHotkey("treasureMapCopy", "").applyTranslationKey(CLIENT_KEY);
    private static final List<IConfigBase> TREASURE_MAP_CHILDREN = List.of(TREASURE_MAP_TOOLTIP, TREASURE_MAP_HUD, TREASURE_MAP_AVOID_MINIHUD, TREASURE_MAP_DISTANCE, TREASURE_MAP_DIRECTION, TREASURE_MAP_ACCURACY, TREASURE_MAP_EXPLORER, TREASURE_MAP_CUSTOM_TYPES, TREASURE_MAP_HUD_X, TREASURE_MAP_HUD_Y, TREASURE_MAP_HUD_SCALE, TREASURE_MAP_HUD_COLOR, TREASURE_MAP_COPY);
    //#endif

    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed CONTAINER_COMPARATOR_OUTPUT = new ConfigBooleanHotkeyed(
            "containerComparatorOutput", false, "").apply(CLIENT_KEY);
    private static final ConfigBoolean CONTAINER_COMPARATOR_EXPANDED = new ConfigBoolean(
            "containerComparatorExpanded", false).apply(CLIENT_KEY);
    public static final ConfigBoolean CONTAINER_COMPARATOR_ICON = new ConfigBoolean(
            "containerComparatorIcon", true).apply(CLIENT_KEY);
    public static final ConfigBoolean CONTAINER_COMPARATOR_TOOLTIP = new ConfigBoolean(
            "containerComparatorTooltip", true).apply(CLIENT_KEY);
    public static final ConfigBoolean CONTAINER_COMPARATOR_COLOR = new ConfigBoolean(
            "containerComparatorColor", false).apply(CLIENT_KEY);
    private static final List<IConfigBase> CONTAINER_COMPARATOR_CHILDREN = List.of(
            CONTAINER_COMPARATOR_ICON, CONTAINER_COMPARATOR_TOOLTIP, CONTAINER_COMPARATOR_COLOR);
    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed GUI_OPACITY = new ConfigBooleanHotkeyed("guiOpacity", false, "").apply(CLIENT_KEY);
    private static final ConfigBoolean GUI_OPACITY_EXPANDED = new ConfigBoolean("guiOpacityExpanded", false).apply(CLIENT_KEY);
    public static final ConfigInteger GUI_OPACITY_PANEL = new ConfigInteger("guiOpacityPanel", 100, 0, 100, true).apply(CLIENT_KEY);
    public static final ConfigInteger GUI_OPACITY_BACKGROUND = new ConfigInteger("guiOpacityBackground", 75, 0, 100, true).apply(CLIENT_KEY);
    public static final ConfigBoolean GUI_OPACITY_NO_BLUR = new ConfigBoolean("guiOpacityNoBlur", false).apply(CLIENT_KEY);
    private static final List<IConfigBase> GUI_OPACITY_CHILDREN = List.of(
            GUI_OPACITY_PANEL, GUI_OPACITY_BACKGROUND, GUI_OPACITY_NO_BLUR);

    public static final ConfigBooleanHotkeyed BETTER_ADVANCEMENTS = new ConfigBooleanHotkeyed("betterAdvancements", false, "").apply(CLIENT_KEY);
    private static final ConfigBoolean ADVANCEMENTS_EXPANDED = new ConfigBoolean("betterAdvancementsExpanded", false).apply(CLIENT_KEY);
    public static final ConfigBoolean ADVANCEMENTS_SHOW_UNCOMPLETED = new ConfigBoolean("advancementsShowUncompleted", true).apply(CLIENT_KEY);
    public static final ConfigBoolean ADVANCEMENTS_DETAILS = new ConfigBoolean("advancementsDetails", true).apply(CLIENT_KEY);
    public static final ConfigBoolean ADVANCEMENTS_BIGGER = new ConfigBoolean("advancementsBigger", true).apply(CLIENT_KEY);
    public static final ConfigInteger ADVANCEMENTS_MARGIN = new ConfigInteger("advancementsMargin", 16, 4, 48, true).apply(CLIENT_KEY);
    private static final List<IConfigBase> ADVANCEMENTS_CHILDREN = List.of(
            ADVANCEMENTS_SHOW_UNCOMPLETED, ADVANCEMENTS_DETAILS, ADVANCEMENTS_BIGGER, ADVANCEMENTS_MARGIN);
    //#endif
    //#endif
//#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed RANGE_FEEDING = new ConfigBooleanHotkeyed("rangeFeeding", false, "").apply(CLIENT_KEY);
    public static final ConfigBoolean RANGE_FEEDING_EXPANDED = new ConfigBoolean("rangeFeedingExpanded", false).apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed RANGE_FEEDING_SKIP_BABIES = new ConfigBooleanHotkeyed("rangeFeedingSkipBabies", true, "").apply(CLIENT_KEY);
    public static final ConfigHotkey RANGE_FEEDING_HOLD = new ConfigHotkey("rangeFeedingHold", "",
            KeybindSettings.create(KeybindSettings.Context.INGAME, KeyAction.BOTH, true, true, false, true)).apply(CLIENT_KEY);
    public static final ActionHotkey RANGE_FEEDING_ONCE = new ActionHotkey("rangeFeedingOnce", "").applyTranslationKey(CLIENT_KEY);
    public static final ConfigInteger RANGE_FEEDING_RANGE = new ConfigInteger("rangeFeedingRange", 3, 1, 64, true).apply(CLIENT_KEY);
    public static final ConfigInteger RANGE_FEEDING_INTERVAL = new ConfigInteger("rangeFeedingInterval", 4, 1, 200, true).apply(CLIENT_KEY);
    public static final ConfigOptionList RANGE_FEEDING_LIST_MODE = new ConfigOptionList("rangeFeedingListMode", RangeFeedingListMode.NONE).apply(CLIENT_KEY);
    public static final ConfigStringList RANGE_FEEDING_BLACKLIST = new ConfigStringList("rangeFeedingBlacklist", ImmutableList.of()).apply(CLIENT_KEY);
    public static final ConfigStringList RANGE_FEEDING_WHITELIST = new ConfigStringList("rangeFeedingWhitelist", ImmutableList.of()).apply(CLIENT_KEY);
    private static final List<IConfigBase> RANGE_FEEDING_CHILDREN = List.of(RANGE_FEEDING_SKIP_BABIES, RANGE_FEEDING_HOLD,
            RANGE_FEEDING_ONCE, RANGE_FEEDING_RANGE, RANGE_FEEDING_INTERVAL, RANGE_FEEDING_LIST_MODE, RANGE_FEEDING_BLACKLIST, RANGE_FEEDING_WHITELIST);
    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed AUTO_KELP_CLEARING = new ConfigBooleanHotkeyed(
            "autoKelpClearing", false, "").apply(CLIENT_KEY);
    public static final ConfigBoolean AUTO_KELP_EXPANDED = new ConfigBoolean("autoKelpExpanded", false).apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed AUTO_KELP_DISABLE_ON_GUI = new ConfigBooleanHotkeyed("autoKelpDisableOnGui", false, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed AUTO_KELP_ROOT_ONLY = new ConfigBooleanHotkeyed("autoKelpRootOnly", true, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed AUTO_KELP_SELECTION_ONLY = new ConfigBooleanHotkeyed("autoKelpSelectionOnly", false, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed AUTO_KELP_CUSTOM_REACH_ENABLED = new ConfigBooleanHotkeyed("autoKelpCustomReachEnabled", false, "").apply(CLIENT_KEY);
    public static final ConfigDouble AUTO_KELP_CUSTOM_REACH = new ConfigDouble("autoKelpCustomReach", 4.5D, 1.0D, 8.0D, true).apply(CLIENT_KEY);
    public static final ConfigInteger AUTO_KELP_BLOCKS_PER_TICK = new ConfigInteger("autoKelpBlocksPerTick", 2, 1, 4, true).apply(CLIENT_KEY);
    private static final List<IConfigBase> AUTO_KELP_CHILDREN = List.of(AUTO_KELP_DISABLE_ON_GUI, AUTO_KELP_ROOT_ONLY, AUTO_KELP_SELECTION_ONLY,
            AUTO_KELP_CUSTOM_REACH_ENABLED, AUTO_KELP_CUSTOM_REACH, AUTO_KELP_BLOCKS_PER_TICK);
    //#endif
    public static final ConfigBooleanHotkeyed AUTO_EAT = new ConfigBooleanHotkeyed(
            "autoEat", false, "").apply(CLIENT_KEY);
    public static final ConfigBoolean AUTO_EAT_EXPANDED = new ConfigBoolean("autoEatExpanded", false).apply(CLIENT_KEY);
    public static final ConfigInteger AUTO_EAT_START_HUNGER = new ConfigInteger("autoEatStartHunger", 14, 1, 19, true).apply(CLIENT_KEY);
    public static final ConfigInteger AUTO_EAT_TARGET_HUNGER = new ConfigInteger("autoEatTargetHunger", 20, 1, 20, true).apply(CLIENT_KEY);
    public static final ConfigOptionList AUTO_EAT_SOURCE = new ConfigOptionList("autoEatSource", AutoEatSourceMode.HOTBAR).apply(CLIENT_KEY);
    public static final ConfigHotkey AUTO_EAT_SOURCE_HOTKEY = new ConfigHotkey("autoEatSourceHotkey", "").apply(CLIENT_KEY);
    public static final ConfigOptionList AUTO_EAT_PRIORITY = new ConfigOptionList("autoEatPriority", AutoEatFoodPriority.SMART).apply(CLIENT_KEY);
    public static final ConfigOptionList AUTO_EAT_FILTER_MODE = new ConfigOptionList("autoEatFilterMode", AutoEatFilterMode.WHITELIST).apply(CLIENT_KEY);
    public static final ConfigStringList AUTO_EAT_WHITELIST = new ConfigStringList("autoEatWhitelist",
            ImmutableList.of("minecraft:golden_carrot", "minecraft:cooked_porkchop", "minecraft:bread")).apply(CLIENT_KEY);
    public static final ConfigStringList AUTO_EAT_BLACKLIST = new ConfigStringList("autoEatBlacklist",
            ImmutableList.of("minecraft:golden_apple", "minecraft:enchanted_golden_apple")).apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed AUTO_EAT_RESTORE_SLOT = new ConfigBooleanHotkeyed("autoEatRestoreSlot", true, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed AUTO_EAT_SILENT = new ConfigBooleanHotkeyed("autoEatSilent", false, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed AUTO_EAT_PAUSE_COMBAT = new ConfigBooleanHotkeyed("autoEatPauseCombat", true, "").apply(CLIENT_KEY);
    private static final List<IConfigBase> AUTO_EAT_CHILDREN = List.of(AUTO_EAT_START_HUNGER, AUTO_EAT_TARGET_HUNGER,
            AUTO_EAT_SOURCE, AUTO_EAT_SOURCE_HOTKEY, AUTO_EAT_PRIORITY, AUTO_EAT_FILTER_MODE,
            AUTO_EAT_WHITELIST, AUTO_EAT_BLACKLIST, AUTO_EAT_RESTORE_SLOT, AUTO_EAT_SILENT, AUTO_EAT_PAUSE_COMBAT);
    public static final ConfigBooleanHotkeyed BETTER_BOSS_BAR = new ConfigBooleanHotkeyed("betterBossBar", false, "").apply(CLIENT_KEY);
    public static final ConfigBoolean BETTER_BOSS_BAR_EXPANDED = new ConfigBoolean("betterBossBarExpanded", false).apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed BOSS_BAR_SHOW_HEALTH = new ConfigBooleanHotkeyed("bossBarShowHealth", false, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed BOSS_BAR_COMPACT = new ConfigBooleanHotkeyed("bossBarCompact", false, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed BOSS_BAR_MERGE = new ConfigBooleanHotkeyed("bossBarMerge", true, "").apply(CLIENT_KEY);
    public static final ConfigBoolean BOSS_BAR_MERGE_EXPANDED = new ConfigBoolean(
            "bossBarMergeExpanded", false).apply(CLIENT_KEY);
    public static final ConfigOptionList BOSS_BAR_MERGE_MATCH_MODE = new ConfigOptionList(
            "bossBarMergeMatchMode", BossBarMergeMatchMode.NAME_STYLE).apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed BOSS_BAR_MERGE_DIFFERENT_HEALTH = new ConfigBooleanHotkeyed(
            "bossBarMergeDifferentHealth", false, "").apply(CLIENT_KEY);
    public static final ConfigOptionList BOSS_BAR_MERGE_PROGRESS_MODE = new ConfigOptionList(
            "bossBarMergeProgressMode", BossBarMergeProgressMode.AVERAGE).apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed BOSS_BAR_MERGE_SHOW_COUNT = new ConfigBooleanHotkeyed(
            "bossBarMergeShowCount", true, "").apply(CLIENT_KEY);
    public static final ConfigInteger BOSS_BAR_MERGE_MAX_BARS = new ConfigInteger(
            "bossBarMergeMaxBars", 0, 0, 30, true).apply(CLIENT_KEY);
    private static final List<IConfigBase> BOSS_BAR_MERGE_CHILDREN = List.of(
            BOSS_BAR_MERGE_MATCH_MODE, BOSS_BAR_MERGE_DIFFERENT_HEALTH,
            BOSS_BAR_MERGE_PROGRESS_MODE, BOSS_BAR_MERGE_SHOW_COUNT, BOSS_BAR_MERGE_MAX_BARS);
    public static final ConfigInteger BOSS_BAR_SCALE = new ConfigInteger("bossBarScale", 100, 50, 200, true).apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed BOSS_BAR_HOLD_ONLY = new ConfigBooleanHotkeyed("bossBarHoldOnly", false, "").apply(CLIENT_KEY);
    public static final ConfigHotkey BOSS_BAR_HOLD_KEY = new ConfigHotkey("bossBarHoldKey", "", KeybindSettings.MODIFIER_INGAME).apply(CLIENT_KEY);
    private static final List<IConfigBase> BETTER_BOSS_BAR_CHILDREN = List.of(
            BOSS_BAR_MERGE, BOSS_BAR_SHOW_HEALTH, BOSS_BAR_COMPACT, BOSS_BAR_SCALE, BOSS_BAR_HOLD_ONLY, BOSS_BAR_HOLD_KEY);
    public static final ConfigBooleanHotkeyed INVISIBLE_BLOCKS = new ConfigBooleanHotkeyed("invisibleBlocks", false, "").apply(CLIENT_KEY);
    public static final ConfigBoolean INVISIBLE_BLOCKS_EXPANDED = new ConfigBoolean("invisibleBlocksExpanded", false).apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed INVISIBLE_SHOW_BARRIER = new ConfigBooleanHotkeyed("invisibleShowBarrier", true, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed INVISIBLE_SHOW_LIGHT = new ConfigBooleanHotkeyed("invisibleShowLight", true, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed INVISIBLE_SHOW_STRUCTURE_VOID = new ConfigBooleanHotkeyed("invisibleShowStructureVoid", true, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed INVISIBLE_HOLD_ONLY = new ConfigBooleanHotkeyed("invisibleHoldOnly", false, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed INVISIBLE_BYPASS_TWEAKEROO_PARTICLES = new ConfigBooleanHotkeyed(
            "invisibleBypassTweakerooParticles", false, "").apply(CLIENT_KEY);
    public static final ConfigHotkey INVISIBLE_HOLD_KEY = new ConfigHotkey("invisibleHoldKey", "", KeybindSettings.MODIFIER_INGAME).apply(CLIENT_KEY);
    private static final List<IConfigBase> INVISIBLE_BLOCK_CHILDREN = List.of(
            INVISIBLE_SHOW_BARRIER, INVISIBLE_SHOW_LIGHT, INVISIBLE_SHOW_STRUCTURE_VOID,
            INVISIBLE_BYPASS_TWEAKEROO_PARTICLES, INVISIBLE_HOLD_ONLY, INVISIBLE_HOLD_KEY);
    public static final ConfigBooleanHotkeyed REMOVE_COOLDOWN_ANIMATIONS = new ConfigBooleanHotkeyed("removeCooldownAnimations", false, "").apply(CLIENT_KEY);
    public static final ConfigBoolean REMOVE_COOLDOWN_EXPANDED = new ConfigBoolean("removeCooldownExpanded", false).apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed REMOVE_ATTACK_SWING = new ConfigBooleanHotkeyed("removeAttackSwing", false, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed REMOVE_INTERACT_SWING = new ConfigBooleanHotkeyed("removeInteractSwing", false, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed REMOVE_ITEM_COOLDOWN_OVERLAY = new ConfigBooleanHotkeyed("removeItemCooldownOverlay", false, "").apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed REMOVE_EQUIP_ANIMATION = new ConfigBooleanHotkeyed("removeEquipAnimation", false, "").apply(CLIENT_KEY);
    private static final List<IConfigBase> REMOVE_COOLDOWN_CHILDREN = List.of(
            REMOVE_ATTACK_SWING, REMOVE_INTERACT_SWING, REMOVE_ITEM_COOLDOWN_OVERLAY, REMOVE_EQUIP_ANIMATION);
//#endif
//#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed ITEM_DESPAWN_TIMER = new ConfigBooleanHotkeyed(
            "itemDespawnTimer", false, "").apply(CLIENT_KEY);
    public static final ConfigOptionList ITEM_DESPAWN_SOURCE = new ConfigOptionList(
            "itemDespawnSource", ItemDespawnDataSource.AUTO).apply(CLIENT_KEY);
    public static final ConfigOptionList ITEM_DESPAWN_FORMAT = new ConfigOptionList(
            "itemDespawnFormat", ItemDespawnTimeFormat.MINUTES).apply(CLIENT_KEY);
    //#if MC >= 1.21.1
    public static final ConfigOptionList ITEM_DESPAWN_DISPLAY = new ConfigOptionList(
            "itemDespawnDisplay", AggregationCountDisplayMode.ALWAYS).apply(CLIENT_KEY);
    public static final ConfigHotkey ITEM_DESPAWN_DISPLAY_HOTKEY = new ConfigHotkey(
            "itemDespawnDisplayHotkey", "").apply(CLIENT_KEY);
    //#endif
    public static final ConfigBoolean ITEM_DESPAWN_THROUGH_WALLS = new ConfigBoolean(
            "itemDespawnThroughWalls", true).apply(CLIENT_KEY);
    public static final ConfigInteger ITEM_DESPAWN_MAX_LABELS = new ConfigInteger(
            "itemDespawnMaxLabels", 64, 8, 256, true).apply(CLIENT_KEY);
    public static final ConfigInteger ITEM_DESPAWN_SYNC_INTERVAL = new ConfigInteger(
            "itemDespawnSyncInterval", 20, 10, 200, true).apply(CLIENT_KEY);
    public static final ConfigInteger ITEM_DESPAWN_DISTANCE = new ConfigInteger(
            "itemDespawnDistance", 64, 8, 128, true).apply(CLIENT_KEY);
    public static final ConfigBoolean ITEM_DESPAWN_EXPANDED = new ConfigBoolean(
            "itemDespawnExpanded", false).apply(CLIENT_KEY);
    private static final List<IConfigBase> ITEM_DESPAWN_CHILDREN = List.of(
            //#if MC >= 1.21.1
            ITEM_DESPAWN_DISPLAY, ITEM_DESPAWN_DISPLAY_HOTKEY,
            //#endif
            ITEM_DESPAWN_SOURCE, ITEM_DESPAWN_FORMAT, ITEM_DESPAWN_THROUGH_WALLS,
            ITEM_DESPAWN_MAX_LABELS, ITEM_DESPAWN_SYNC_INTERVAL, ITEM_DESPAWN_DISTANCE);
//#endif
    public static final ConfigBooleanHotkeyed DISABLE_PAUSED_ITEM_TRAJECTORY_PREDICTION = new ConfigBooleanHotkeyed(
            "disablePausedItemTrajectoryPrediction", false, "").apply(CLIENT_KEY);
//#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed ENTITY_GLOW_HIGHLIGHT = new ConfigBooleanHotkeyed(
            "entityGlowHighlight", false, "").apply(CLIENT_KEY);
    public static final ConfigOptionList ENTITY_GLOW_MODE = new ConfigOptionList(
            "entityGlowMode", EntityGlowMode.ALL).apply(CLIENT_KEY);
    public static final ConfigHotkey ENTITY_GLOW_MODE_HOTKEY = new ConfigHotkey(
            "entityGlowModeHotkey", "").apply(CLIENT_KEY);
    public static final ConfigColor ENTITY_GLOW_ALL_COLOR = new ConfigColor(
            "entityGlowAllColor", "#FFFFFFFF").apply(CLIENT_KEY);
    public static final ConfigInteger BLOCK_GLOW_DISTANCE = new ConfigInteger("blockGlowDistance",
            io.github.halfmasa.xaerobinding.feature.EntityGlowRule.DEFAULT_BLOCK_DISTANCE, 1,
            io.github.halfmasa.xaerobinding.feature.EntityGlowRule.MAX_BLOCK_DISTANCE, true).apply(CLIENT_KEY);
    public static final ActionConfig ENTITY_GLOW_RULE_EDITOR = new ActionConfig(
            "entityGlowRuleEditor", "halfmasa.gui.entity_glow.manage").applyTranslationKey(CLIENT_KEY);
    public static final ConfigBoolean ENTITY_GLOW_EXPANDED = new ConfigBoolean(
            "entityGlowExpanded", false).apply(CLIENT_KEY);
    public static final ConfigStringList ENTITY_GLOW_RULES = new ConfigStringList(
            "entityGlowRules", ImmutableList.of()).apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed BLOCK_GLOW_HIGHLIGHT = new ConfigBooleanHotkeyed(
            "blockGlowHighlight", false, "").apply(CLIENT_KEY);
    public static final ActionConfig BLOCK_GLOW_RULE_EDITOR = new ActionConfig(
            "blockGlowRuleEditor", "halfmasa.gui.entity_glow.manage").applyTranslationKey(CLIENT_KEY);
    public static final ConfigBoolean BLOCK_GLOW_EXPANDED = new ConfigBoolean(
            "blockGlowExpanded", false).apply(CLIENT_KEY);
    public static final ConfigStringList BLOCK_GLOW_RULES = new ConfigStringList(
            "blockGlowRules", ImmutableList.of()).apply(CLIENT_KEY);
    private static final List<IConfigBase> ENTITY_GLOW_CHILDREN = List.of(
            ENTITY_GLOW_MODE_HOTKEY, ENTITY_GLOW_MODE, ENTITY_GLOW_ALL_COLOR, ENTITY_GLOW_RULE_EDITOR);
    private static final List<IConfigBase> BLOCK_GLOW_CHILDREN = List.of(BLOCK_GLOW_DISTANCE, BLOCK_GLOW_RULE_EDITOR);
//#endif
    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed AUTO_OPEN_CHAT = new ConfigBooleanHotkeyed(
            "autoOpenChat", false, "").apply(CLIENT_KEY);
    public static final ConfigBoolean AUTO_OPEN_CHAT_EXPANDED = new ConfigBoolean(
            "autoOpenChatExpanded", false).apply(CLIENT_KEY);
    public static final ConfigBoolean AUTO_OPEN_CHAT_RESTORE_POINTER = new ConfigBoolean(
            "autoOpenChatRestorePointer", true).apply(CLIENT_KEY);
    public static final ConfigStringList AUTO_OPEN_CHAT_STOP_MESSAGES = new ConfigStringList(
            "autoOpenChatStopMessages", ImmutableList.of()).apply(CLIENT_KEY);
    //#endif

    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed PLACEMENT_PREVIEW = new ConfigBooleanHotkeyed("tweakBlockPlacementPreview", false, "").apply(CLIENT_KEY);
    public static final ConfigOptionList PLACEMENT_PREVIEW_MODE = new ConfigOptionList("blockPlacementPreviewMode", io.github.halfmasa.xaerobinding.feature.placementpreview.PlacementPreviewOptions.MODEL).apply(CLIENT_KEY);
    public static final ConfigInteger PLACEMENT_PREVIEW_OPACITY = new ConfigInteger("blockPlacementPreviewOpacity", 45, 10, 100, true).apply(CLIENT_KEY);
    public static final ConfigOptionList PLACEMENT_PREVIEW_FILTER = new ConfigOptionList("blockPlacementPreviewFilter", io.github.halfmasa.xaerobinding.feature.placementpreview.PlacementPreviewFilter.ALL).apply(CLIENT_KEY);
    public static final ConfigBoolean PLACEMENT_PREVIEW_EXPANDED = new ConfigBoolean("blockPlacementPreviewExpanded", false).apply(CLIENT_KEY);
    public static final ConfigBoolean PLACEMENT_PREVIEW_FLUID = new ConfigBoolean("blockPlacementPreviewFluid", true).apply(CLIENT_KEY);
    public static final ConfigBoolean PLACEMENT_PREVIEW_FLUID_EXPANDED = new ConfigBoolean("blockPlacementPreviewFluidExpanded", false).apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed PLACEMENT_PREVIEW_WATER = new ConfigBooleanHotkeyed("blockPlacementPreviewWater", false, "").apply(CLIENT_KEY);
    public static final ConfigInteger PLACEMENT_PREVIEW_WATER_RADIUS = new ConfigInteger("blockPlacementPreviewWaterRadius", 16, 7, 32, true).apply(CLIENT_KEY);
    public static final ConfigInteger PLACEMENT_PREVIEW_WATER_DEPTH = new ConfigInteger("blockPlacementPreviewWaterDepth", 32, 1, 64, true).apply(CLIENT_KEY);
    public static final ConfigInteger PLACEMENT_PREVIEW_WATER_OPACITY = new ConfigInteger("blockPlacementPreviewWaterOpacity", 30, 5, 80, true).apply(CLIENT_KEY);
    public static final ConfigBooleanHotkeyed PLACEMENT_PREVIEW_LAVA = new ConfigBooleanHotkeyed("blockPlacementPreviewLava", false, "").apply(CLIENT_KEY);
    public static final ConfigInteger PLACEMENT_PREVIEW_LAVA_RADIUS = new ConfigInteger("blockPlacementPreviewLavaRadius", 16, 7, 32, true).apply(CLIENT_KEY);
    public static final ConfigInteger PLACEMENT_PREVIEW_LAVA_DEPTH = new ConfigInteger("blockPlacementPreviewLavaDepth", 32, 1, 64, true).apply(CLIENT_KEY);
    public static final ConfigInteger PLACEMENT_PREVIEW_LAVA_OPACITY = new ConfigInteger("blockPlacementPreviewLavaOpacity", 30, 5, 80, true).apply(CLIENT_KEY);
    public static final ConfigBoolean PLACEMENT_PREVIEW_NEIGHBOURS = new ConfigBoolean("blockPlacementPreviewNeighbours", true).apply(CLIENT_KEY);
    public static final ConfigBoolean PLACEMENT_PREVIEW_INVALID = new ConfigBoolean("blockPlacementPreviewInvalid", true).apply(CLIENT_KEY);
    public static final ConfigBoolean PLACEMENT_PREVIEW_OFFHAND = new ConfigBoolean("blockPlacementPreviewOffhand", true).apply(CLIENT_KEY);
    public static final ConfigBoolean PLACEMENT_PREVIEW_TWEAKEROO = new ConfigBoolean("blockPlacementPreviewTweakeroo", true).apply(CLIENT_KEY);
    public static final ConfigStringList PLACEMENT_PREVIEW_WHITELIST = new ConfigStringList("blockPlacementPreviewWhitelist", ImmutableList.of()).apply(CLIENT_KEY);
    public static final ConfigStringList PLACEMENT_PREVIEW_BLACKLIST = new ConfigStringList("blockPlacementPreviewBlacklist", ImmutableList.of()).apply(CLIENT_KEY);
    private static final List<IConfigBase> PLACEMENT_PREVIEW_CHILDREN = List.of(PLACEMENT_PREVIEW_MODE, PLACEMENT_PREVIEW_OPACITY, PLACEMENT_PREVIEW_FILTER, PLACEMENT_PREVIEW_NEIGHBOURS, PLACEMENT_PREVIEW_INVALID, PLACEMENT_PREVIEW_OFFHAND, PLACEMENT_PREVIEW_TWEAKEROO, PLACEMENT_PREVIEW_WHITELIST, PLACEMENT_PREVIEW_BLACKLIST, PLACEMENT_PREVIEW_FLUID);
    private static final List<IConfigBase> PLACEMENT_PREVIEW_FLUID_CHILDREN = List.of(PLACEMENT_PREVIEW_WATER, PLACEMENT_PREVIEW_WATER_RADIUS, PLACEMENT_PREVIEW_WATER_DEPTH, PLACEMENT_PREVIEW_WATER_OPACITY, PLACEMENT_PREVIEW_LAVA, PLACEMENT_PREVIEW_LAVA_RADIUS, PLACEMENT_PREVIEW_LAVA_DEPTH, PLACEMENT_PREVIEW_LAVA_OPACITY);
    //#endif

    //#if MC >= 1.21.1
    public static final ConfigBoolean ALL_MODE_HUD = new ConfigBoolean(
            "allModeHud", false).apply(CLIENT_KEY);
    private static final ConfigBoolean ALL_MODE_HUD_EXPANDED = new ConfigBoolean(
            "allModeHudExpanded", false).apply(CLIENT_KEY);
    public static final ConfigBoolean CREATIVE_STATUS_BAR = new ConfigBoolean(
            "creativeStatusBar", true).apply(CLIENT_KEY);
    public static final ConfigBoolean SPECTATOR_STATUS_BAR = new ConfigBoolean(
            "spectatorStatusBar", true).apply(CLIENT_KEY);
    public static final ConfigBoolean SPECTATOR_HOTBAR = new ConfigBoolean(
            "spectatorHotbar", false).apply(CLIENT_KEY);
    public static final ConfigBoolean GAME_MODE_ICON = new ConfigBoolean(
            "gameModeIcon", true).apply(CLIENT_KEY);
    public static final ConfigBoolean ADVENTURE_MODE_ICON = new ConfigBoolean(
            "adventureModeIcon", true).apply(CLIENT_KEY);
    public static final ConfigBoolean ALL_MODE_EXPERIENCE_BAR = new ConfigBoolean(
            "allModeExperienceBar", true).apply(CLIENT_KEY);
    private static final List<IConfigBase> ALL_MODE_HUD_CHILDREN = List.of(
            CREATIVE_STATUS_BAR, SPECTATOR_STATUS_BAR, SPECTATOR_HOTBAR,
            GAME_MODE_ICON, ADVENTURE_MODE_ICON, ALL_MODE_EXPERIENCE_BAR);
    //#endif

    public static final ConfigBoolean SPECTATOR_CROSSHAIR = new ConfigBoolean(
            "spectatorCrosshair", false).apply(CLIENT_KEY);

    //#if MC >= 1.21.1
    public static final ConfigBoolean AUTO_LOGGER_SUBSCRIPTION = new ConfigBoolean("autoLoggerSubscription", false).apply(CLIENT_KEY);
    public static final ConfigBoolean LOGGER_EXPANDED = new ConfigBoolean("autoLoggerSubscriptionExpanded", false).apply(CLIENT_KEY);
    public static final ConfigBoolean LOGGER_CLEAR = new ConfigBoolean("loggerClearBeforeSubscribe", false).apply(CLIENT_KEY);
    public static final ConfigBoolean LOGGER_SINGLEPLAYER = new ConfigBoolean("loggerApplySingleplayer", true).apply(CLIENT_KEY);
    public static final ConfigBoolean LOGGER_MULTIPLAYER = new ConfigBoolean("loggerApplyMultiplayer", true).apply(CLIENT_KEY);
    public static final ConfigInteger LOGGER_DELAY = new ConfigInteger("loggerJoinDelay", 40, 0, 600, true).apply(CLIENT_KEY);
    public static final ConfigInteger LOGGER_INTERVAL = new ConfigInteger("loggerCommandInterval", 5, 1, 200, true).apply(CLIENT_KEY);
    public static final ConfigStringList LOGGER_LIST = new ConfigStringList("loggerSubscriptionList", ImmutableList.of()).apply(CLIENT_KEY);
    public static final ConfigBoolean LOGGER_FEEDBACK = new ConfigBoolean("loggerShowFeedback", true).apply(CLIENT_KEY);
    public static final ActionHotkey LOGGER_APPLY = new ActionHotkey("loggerApplyHotkey", "").applyTranslationKey(CLIENT_KEY);
    public static final ActionHotkey LOGGER_CLEAR_NOW = new ActionHotkey("loggerClearNow", "").applyTranslationKey(CLIENT_KEY);
    private static final List<IConfigBase> LOGGER_CHILDREN = List.of(LOGGER_CLEAR, LOGGER_SINGLEPLAYER,
            LOGGER_MULTIPLAYER, LOGGER_DELAY, LOGGER_INTERVAL, LOGGER_LIST, LOGGER_FEEDBACK, LOGGER_APPLY, LOGGER_CLEAR_NOW);
    //#endif

    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed FREE_CROSSHAIR = new ConfigBooleanHotkeyed("freeCrosshair", false, "").apply(CLIENT_KEY);
    private static final ConfigBoolean FREE_CROSSHAIR_EXPANDED = new ConfigBoolean("freeCrosshairExpanded", false).apply(CLIENT_KEY);
    public static final ConfigHotkey FREE_CROSSHAIR_HOLD = new ConfigHotkey("freeCrosshairHold", "",
            KeybindSettings.create(KeybindSettings.Context.INGAME, KeyAction.BOTH, true, true, false, true)).apply(CLIENT_KEY);
    public static final ConfigBoolean FREE_CROSSHAIR_DISABLE_GUI = new ConfigBoolean("freeCrosshairDisableGui", true).apply(CLIENT_KEY);
    public static final ConfigDouble FREE_CROSSHAIR_SENSITIVITY = new ConfigDouble("freeCrosshairSensitivity", 1.0, 0.1, 3.0, true).apply(CLIENT_KEY);
    public static final ConfigDouble FREE_CROSSHAIR_EDGE = new ConfigDouble("freeCrosshairEdge", 0.15, 0.05, 0.35, true).apply(CLIENT_KEY);
    public static final ConfigInteger FREE_CROSSHAIR_SPEED = new ConfigInteger("freeCrosshairSpeed", 180, 30, 360, true).apply(CLIENT_KEY);
    public static final ConfigDouble FREE_CROSSHAIR_EXPONENT = new ConfigDouble("freeCrosshairExponent", 2.0, 1.0, 4.0, true).apply(CLIENT_KEY);
    public static final ConfigBoolean FREE_CROSSHAIR_INVERT_Y = new ConfigBoolean("freeCrosshairInvertY", false).apply(CLIENT_KEY);
    private static final List<IConfigBase> FREE_CROSSHAIR_CHILDREN = List.of(FREE_CROSSHAIR_HOLD,
            FREE_CROSSHAIR_DISABLE_GUI, FREE_CROSSHAIR_SENSITIVITY, FREE_CROSSHAIR_EDGE,
            FREE_CROSSHAIR_SPEED, FREE_CROSSHAIR_EXPONENT, FREE_CROSSHAIR_INVERT_Y);
    //#endif

    public static final List<IConfigBase> CLIENT = Stream.of(
            //#if MC >= 1.21.1
            List.<IConfigBase>of(FREE_CROSSHAIR, FREE_CROSSHAIR_EXPANDED), FREE_CROSSHAIR_CHILDREN,
            //#endif
            List.<IConfigBase>of(SPECTATOR_CROSSHAIR),
    //#if MC >= 1.21.1
            List.<IConfigBase>of(AUTO_LOGGER_SUBSCRIPTION, LOGGER_EXPANDED), LOGGER_CHILDREN,
    //#endif
    //#if MC >= 1.21.1
            List.<IConfigBase>of(TREASURE_MAP_COORDINATES, TREASURE_MAP_EXPANDED), TREASURE_MAP_CHILDREN,
    //#endif

            //#if MC >= 1.21.1
            List.<IConfigBase>of(ALL_MODE_HUD, ALL_MODE_HUD_EXPANDED), ALL_MODE_HUD_CHILDREN,
            List.<IConfigBase>of(CONTAINER_COMPARATOR_OUTPUT, CONTAINER_COMPARATOR_EXPANDED), CONTAINER_COMPARATOR_CHILDREN,
    //#if MC >= 1.21.1
            List.<IConfigBase>of(GUI_OPACITY, GUI_OPACITY_EXPANDED), GUI_OPACITY_CHILDREN,
            List.<IConfigBase>of(BETTER_ADVANCEMENTS, ADVANCEMENTS_EXPANDED), ADVANCEMENTS_CHILDREN,
    //#endif
            //#endif
            //#if MC >= 1.21.1
            io.github.halfmasa.xaerobinding.better_multiplayer.BetterMultiplayerConfig.ALL,
            //#endif
            List.of(
                    //#if MC >= 1.21.1
                    AUTO_OPEN_CHAT, AUTO_OPEN_CHAT_EXPANDED, AUTO_OPEN_CHAT_RESTORE_POINTER, AUTO_OPEN_CHAT_STOP_MESSAGES,
                    //#endif
                    DISABLE_PAUSED_ITEM_TRAJECTORY_PREDICTION,
//#if MC >= 1.21.1
                    //#if MC >= 1.21.1
                    PLACEMENT_PREVIEW, PLACEMENT_PREVIEW_EXPANDED, PLACEMENT_PREVIEW_MODE, PLACEMENT_PREVIEW_OPACITY,
                    PLACEMENT_PREVIEW_FILTER, PLACEMENT_PREVIEW_NEIGHBOURS, PLACEMENT_PREVIEW_INVALID,
                    PLACEMENT_PREVIEW_OFFHAND, PLACEMENT_PREVIEW_TWEAKEROO,
                    PLACEMENT_PREVIEW_WHITELIST, PLACEMENT_PREVIEW_BLACKLIST,
                    PLACEMENT_PREVIEW_FLUID, PLACEMENT_PREVIEW_FLUID_EXPANDED,
                    PLACEMENT_PREVIEW_WATER, PLACEMENT_PREVIEW_WATER_RADIUS, PLACEMENT_PREVIEW_WATER_DEPTH, PLACEMENT_PREVIEW_WATER_OPACITY,
                    PLACEMENT_PREVIEW_LAVA, PLACEMENT_PREVIEW_LAVA_RADIUS, PLACEMENT_PREVIEW_LAVA_DEPTH, PLACEMENT_PREVIEW_LAVA_OPACITY,
                    //#endif
                    RANGE_FEEDING, RANGE_FEEDING_EXPANDED, RANGE_FEEDING_SKIP_BABIES, RANGE_FEEDING_HOLD,
                    RANGE_FEEDING_ONCE, RANGE_FEEDING_RANGE, RANGE_FEEDING_INTERVAL, RANGE_FEEDING_LIST_MODE, RANGE_FEEDING_BLACKLIST, RANGE_FEEDING_WHITELIST,
                     //#if MC >= 1.21.1
                     AUTO_KELP_CLEARING, AUTO_KELP_EXPANDED, AUTO_KELP_DISABLE_ON_GUI, AUTO_KELP_ROOT_ONLY, AUTO_KELP_SELECTION_ONLY,
                     AUTO_KELP_CUSTOM_REACH_ENABLED, AUTO_KELP_CUSTOM_REACH, AUTO_KELP_BLOCKS_PER_TICK,
                     //#endif
                    AUTO_EAT, AUTO_EAT_EXPANDED, AUTO_EAT_START_HUNGER, AUTO_EAT_TARGET_HUNGER,
                    AUTO_EAT_SOURCE, AUTO_EAT_SOURCE_HOTKEY, AUTO_EAT_PRIORITY, AUTO_EAT_FILTER_MODE,
                    AUTO_EAT_WHITELIST, AUTO_EAT_BLACKLIST, AUTO_EAT_RESTORE_SLOT, AUTO_EAT_SILENT, AUTO_EAT_PAUSE_COMBAT,
                    BETTER_BOSS_BAR, BETTER_BOSS_BAR_EXPANDED,
                    BOSS_BAR_MERGE, BOSS_BAR_MERGE_EXPANDED,
                    BOSS_BAR_MERGE_MATCH_MODE, BOSS_BAR_MERGE_DIFFERENT_HEALTH,
                    BOSS_BAR_MERGE_PROGRESS_MODE, BOSS_BAR_MERGE_SHOW_COUNT, BOSS_BAR_MERGE_MAX_BARS,
                    BOSS_BAR_SHOW_HEALTH, BOSS_BAR_COMPACT, BOSS_BAR_SCALE, BOSS_BAR_HOLD_ONLY, BOSS_BAR_HOLD_KEY,
                    INVISIBLE_BLOCKS, INVISIBLE_BLOCKS_EXPANDED,
                    INVISIBLE_SHOW_BARRIER, INVISIBLE_SHOW_LIGHT, INVISIBLE_SHOW_STRUCTURE_VOID,
                    INVISIBLE_BYPASS_TWEAKEROO_PARTICLES, INVISIBLE_HOLD_ONLY, INVISIBLE_HOLD_KEY,
                    REMOVE_COOLDOWN_ANIMATIONS, REMOVE_COOLDOWN_EXPANDED,
                    REMOVE_ATTACK_SWING, REMOVE_INTERACT_SWING, REMOVE_ITEM_COOLDOWN_OVERLAY, REMOVE_EQUIP_ANIMATION,
//#endif
//#if MC >= 1.21.1
                    ITEM_DESPAWN_TIMER, ITEM_DESPAWN_EXPANDED,
                    //#if MC >= 1.21.1
                    ITEM_DESPAWN_DISPLAY, ITEM_DESPAWN_DISPLAY_HOTKEY,
                    //#endif
                    ITEM_DESPAWN_SOURCE, ITEM_DESPAWN_FORMAT, ITEM_DESPAWN_THROUGH_WALLS,
                    ITEM_DESPAWN_MAX_LABELS, ITEM_DESPAWN_SYNC_INTERVAL, ITEM_DESPAWN_DISTANCE,
//#endif
//#if MC >= 1.21.1
                    ENTITY_GLOW_HIGHLIGHT,
                    ENTITY_GLOW_EXPANDED,
                    ENTITY_GLOW_MODE_HOTKEY,
                    ENTITY_GLOW_MODE,
                    ENTITY_GLOW_ALL_COLOR,
                    ENTITY_GLOW_RULE_EDITOR,
                    ENTITY_GLOW_RULES,
                    BLOCK_GLOW_HIGHLIGHT,
                    BLOCK_GLOW_EXPANDED,
                    BLOCK_GLOW_DISTANCE,
                    BLOCK_GLOW_RULE_EDITOR,
                    BLOCK_GLOW_RULES,
//#endif
                    FAST_WORLD_LOADING_SCREEN,
                    FAST_RESOURCE_PACK_LOADING_SCREEN,
                    KEYBIND_PIE_MENU,
                    KEYBIND_WHEEL_EXPANDED),
            KEYBIND_PIE_SETTINGS,
            List.of(KEYMAP_SETTINGS_GROUP, KEYMAP_SETTINGS_EXPANDED),
            KEYMAP_SETTINGS_CHILDREN,
            List.of(
                    CONFIG_GROUPING_GROUP,
                    CONFIG_GROUPING_EXPANDED),
            CONFIG_GROUPING_CHILDREN,
            //#if MC >= 1.21.1
            List.of(MASA_FAVORITES, MASA_FAVORITES_EXPANDED),
            MASA_FAVORITES_CHILDREN,
            List.of(MASA_BETTER_SWITCHER_EXPANDED),
            MASA_SWITCHER_CHILDREN,
            //#endif

            List.of(
                    CLICK_AND_SEND,
                    MAP_IN_SLOT,
                    MAP_IN_HOTBAR,
                    MAP_IN_INVENTORY,
                    MAP_IN_SLOT_EXPANDED,
                    SERVER_ICON_CACHE,
                    SERVER_ICON_MATCH_MODE,
                    SERVER_ICON_CACHE_LIMIT,
                    CLEAR_SERVER_ICON_CACHE,
                    TOAST_KILLER,
                    SERVER_PINGER_FIX,
                    CONTINGAME_IME,
                    IME_SETTINGS_EXPANDED),
            IME_CHILDREN)
            .flatMap(list -> list.stream().map(config -> (IConfigBase) config))
            .toList();

    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed MINIHUD_PREVIEW_INDEPENDENT = new ConfigBooleanHotkeyed(
            "minihudPreviewIndependent", false, "").apply("halfmasa.config.extensions");
    public static final ConfigBooleanHotkeyed MINIHUD_CONTAINER_PREVIEW_OPTIMIZATION = new ConfigBooleanHotkeyed(
            "minihudContainerPreviewOptimization", false, "").apply("halfmasa.config.extensions");
    //#endif

    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed JADE_LARGE_BARREL = new ConfigBooleanHotkeyed(
            "jadeLargeBarrel", false, "").apply("halfmasa.config.extensions");
    //#endif

    //#if MC == 26.3
    public static final ConfigBooleanHotkeyed VOXY_EXTERNAL_STORAGE = new ConfigBooleanHotkeyed(
            "voxyExternalStorage", false, "").apply("halfmasa.config.extensions");
    public static final ConfigBooleanHotkeyed VOXY_COMPACT_STORAGE = new ConfigBooleanHotkeyed(
            "voxyCompactStorage", false, "").apply("halfmasa.config.extensions");
    public static final ConfigBooleanHotkeyed VOXY_SURFACE_ONLY = new ConfigBooleanHotkeyed(
            "voxySurfaceOnly", false, "").apply("halfmasa.config.extensions");
    public static final ConfigBooleanHotkeyed VOXY_PROTECT_PERIMETERS = new ConfigBooleanHotkeyed(
            "voxyProtectPerimeters", true, "").apply("halfmasa.config.extensions");
    public static final ConfigInteger VOXY_CAVE_DEPTH = new ConfigInteger(
            "voxyCaveDepth", 16, 0, 64, true).apply("halfmasa.config.extensions");
    public static final ConfigBooleanHotkeyed VOXY_PROTECT_BUILDS = new ConfigBooleanHotkeyed(
            "voxyProtectBuilds", true, "").apply("halfmasa.config.extensions");
    public static final ConfigBooleanHotkeyed VOXY_PREDICTION = new ConfigBooleanHotkeyed(
            "voxyPrediction", false, "").apply("halfmasa.config.extensions");
    public static final ConfigOptionList VOXY_PREDICT_QUALITY = new ConfigOptionList(
            "voxyPredictQuality", VoxyPredictQuality.BALANCED).apply("halfmasa.config.extensions");
    public static final ConfigInteger VOXY_PREDICT_THREADS = new ConfigInteger(
            "voxyPredictThreads", 0, 0, 16, true).apply("halfmasa.config.extensions");
    public static final ConfigBooleanHotkeyed VOXY_PREDICT_BAR = new ConfigBooleanHotkeyed(
            "voxyPredictBar", true, "").apply("halfmasa.config.extensions");
    public static final ConfigBooleanHotkeyed VOXY_PREDICT_TREES = new ConfigBooleanHotkeyed(
            "voxyPredictTrees", true, "").apply("halfmasa.config.extensions");
    public static final ConfigInteger VOXY_PREDICT_DENSITY = new ConfigInteger(
            "voxyPredictDensity", 100, 0, 200, true).apply("halfmasa.config.extensions");
    public static final ConfigBooleanHotkeyed VOXY_PREDICT_PROGRESS = new ConfigBooleanHotkeyed(
            "voxyPredictProgress", true, "").apply("halfmasa.config.extensions");
    public static final ConfigInteger VOXY_PREDICT_INTERVAL = new ConfigInteger(
            "voxyPredictInterval", 30, 5, 600, true).apply("halfmasa.config.extensions");
    public static final ConfigBooleanHotkeyed VOXY_PREDICT_THROTTLE = new ConfigBooleanHotkeyed(
            "voxyPredictThrottle", true, "").apply("halfmasa.config.extensions");
    public static final ConfigBooleanHotkeyed VOXY_NUMERIC_INPUT = new ConfigBooleanHotkeyed(
            "voxyNumericInput", false, "").apply("halfmasa.config.extensions");
    public static final ActionHotkey VOXY_MOVE_CACHE = new ActionHotkey(
            "voxyMoveCache", "").applyTranslationKey("halfmasa.config.extensions");
    public static final ActionHotkey VOXY_DELETE_CACHE = new ActionHotkey(
            "voxyDeleteCache", "").applyTranslationKey("halfmasa.config.extensions");
    public static final ConfigBoolean VOXY_EXPANDED = new ConfigBoolean(
            "voxyExpanded", false).apply("halfmasa.config.extensions");
    public static final ConfigGroupHeader VOXY_GROUP = new ConfigGroupHeader(
            "voxyGroup", "halfmasa.config.extensions", VOXY_EXPANDED);
    private static final List<IConfigBase> VOXY_CHILDREN = List.of(VOXY_EXTERNAL_STORAGE,
            VOXY_COMPACT_STORAGE, VOXY_SURFACE_ONLY, VOXY_PROTECT_PERIMETERS, VOXY_CAVE_DEPTH,
            VOXY_PROTECT_BUILDS, VOXY_PREDICTION, VOXY_PREDICT_QUALITY, VOXY_PREDICT_THREADS,
            VOXY_PREDICT_BAR, VOXY_PREDICT_TREES, VOXY_PREDICT_DENSITY,
            VOXY_PREDICT_PROGRESS, VOXY_PREDICT_INTERVAL, VOXY_PREDICT_THROTTLE,
            VOXY_NUMERIC_INPUT, VOXY_MOVE_CACHE, VOXY_DELETE_CACHE);

    public static int voxyPredictStep()
    {
        return ((VoxyPredictQuality) VOXY_PREDICT_QUALITY.getOptionListValue()).step();
    }

    public static void setVoxyPredictStep(int step)
    {
        VOXY_PREDICT_QUALITY.setOptionListValue(VoxyPredictQuality.fromStep(step));
    }
    //#endif

    public static final List<IConfigBase> EXTENSIONS = Stream.of(
            //#if MC >= 1.21.1
            List.<IConfigBase>of(JADE_LARGE_BARREL),
            //#endif
            //#if MC >= 1.21.1
            List.<IConfigBase>of(MINIHUD_CONTAINER_PREVIEW_OPTIMIZATION, MINIHUD_PREVIEW_INDEPENDENT),
            //#endif
            //#if MC == 26.3
            List.<IConfigBase>of(VOXY_GROUP, VOXY_EXPANDED), VOXY_CHILDREN,
            //#endif
            CONFLUX_MAP_CONFIGS,
            ITEM_MANAGER_RECIPE_HISTORY_CONFIGS
            , REFILL_EXTENSION_CONFIGS
    //#if MC >= 1.21.1
            , SCHEMATIC_FILTER_CONFIGS
    //#endif

            ).flatMap(List::stream).toList();

    private static final String DISABLED_KEY = "halfmasa.config.disabled";
    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed FLUID_TRANSPARENCY = new ConfigBooleanHotkeyed(
            "fluidTransparency", false, "").apply(DISABLED_KEY);
    public static final ConfigBoolean FLUID_TRANSPARENCY_EXPANDED = new ConfigBoolean(
            "fluidTransparencyExpanded", true).apply(DISABLED_KEY);
    public static final ConfigBoolean FLUID_TRANSPARENCY_INSIDE = new ConfigBoolean(
            "fluidTransparencyInside", true).apply(DISABLED_KEY);
    public static final ConfigInteger WATER_TRANSPARENCY = new ConfigInteger(
            "waterTransparency", 50, 0, 100, true).apply(DISABLED_KEY);
    public static final ConfigBooleanHotkeyed WATER_TRANSPARENCY_ENABLED = new ConfigBooleanHotkeyed(
            "waterTransparencyEnabled", false, "").apply(DISABLED_KEY);
    public static final ConfigInteger LAVA_TRANSPARENCY = new ConfigInteger(
            "lavaTransparency", 50, 0, 100, true).apply(DISABLED_KEY);
    public static final ConfigBooleanHotkeyed LAVA_TRANSPARENCY_ENABLED = new ConfigBooleanHotkeyed(
            "lavaTransparencyEnabled", false, "").apply(DISABLED_KEY);
    private static final List<IConfigBase> FLUID_TRANSPARENCY_CHILDREN = List.of(
            FLUID_TRANSPARENCY_INSIDE,
            WATER_TRANSPARENCY_ENABLED, WATER_TRANSPARENCY,
            LAVA_TRANSPARENCY_ENABLED, LAVA_TRANSPARENCY);
    //#endif
    public static final ConfigBooleanHotkeyed DISABLE_FLUID_RENDERING = new ConfigBooleanHotkeyed(
            "disableFluidRendering", false, "").apply(DISABLED_KEY);
    public static final ConfigBooleanHotkeyed DISABLE_NON_SOURCE_FLUID_RENDERING = new ConfigBooleanHotkeyed(
            "disableNonSourceFluidRendering", false, "").apply(DISABLED_KEY);
    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed CUSTOM_ENTITY_RENDER_DISABLE = new ConfigBooleanHotkeyed(
            "customEntityRenderDisable", false, "").apply(DISABLED_KEY);
    public static final ConfigBoolean ENTITY_RENDER_DISABLE_EXPANDED = new ConfigBoolean(
            "entityRenderDisableExpanded", false).apply(DISABLED_KEY);
    //#if MC >= 1.21.1
    private static final String ENTITY_FILTER_KEY = "halfmasa.config.render_filter";
    //#else
    //$$ private static final String ENTITY_FILTER_KEY = DISABLED_KEY;
    //#endif
    public static final ConfigOptionList ENTITY_RENDER_DISABLE_MODE = new ConfigOptionList(
            "entityRenderDisableMode", EntityRenderDisableMode.BLACKLIST).apply(ENTITY_FILTER_KEY);
    public static final ConfigHotkey ENTITY_RENDER_DISABLE_MODE_HOTKEY = new ConfigHotkey(
            "entityRenderDisableModeHotkey", "").apply(DISABLED_KEY);
    public static final ConfigStringList ENTITY_RENDER_DISABLE_BLACKLIST = new ConfigStringList(
            "entityRenderDisableBlacklist", ImmutableList.of()).apply(ENTITY_FILTER_KEY);
    public static final ConfigStringList ENTITY_RENDER_DISABLE_WHITELIST = new ConfigStringList(
            "entityRenderDisableWhitelist", ImmutableList.of()).apply(ENTITY_FILTER_KEY);
    public static final ConfigBooleanHotkeyed ENTITY_RENDER_HOLD_SHOW = new ConfigBooleanHotkeyed(
            "entityRenderHoldShow", false, "").apply(DISABLED_KEY);
    public static final ConfigHotkey ENTITY_RENDER_HOLD_SHOW_HOTKEY = new ConfigHotkey(
            "entityRenderHoldShowHotkey", "", KeybindSettings.MODIFIER_INGAME).apply(DISABLED_KEY);
    //#if MC >= 1.21.1
    public static final ConfigHotkey ENTITY_RENDER_GROUP_ADD = new ConfigHotkey("entityRenderGroupAdd", "").apply(DISABLED_KEY);
    //#endif
    private static final List<IConfigBase> ENTITY_RENDER_DISABLE_CHILDREN = List.of(
            ENTITY_RENDER_DISABLE_MODE, ENTITY_RENDER_DISABLE_MODE_HOTKEY, ENTITY_RENDER_DISABLE_BLACKLIST,
            ENTITY_RENDER_DISABLE_WHITELIST, ENTITY_RENDER_HOLD_SHOW, ENTITY_RENDER_HOLD_SHOW_HOTKEY
            //#if MC >= 1.21.1
            , ENTITY_RENDER_GROUP_ADD
            //#endif
            );
    //#endif
    public static final ConfigBooleanHotkeyed ENTITY_RENDER_AGGREGATION = new ConfigBooleanHotkeyed(
            "entityRenderAggregation", false, "").apply(DISABLED_KEY);
//#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed ITEM_RENDER_AGGREGATION = new ConfigBooleanHotkeyed(
            "itemRenderAggregation", true, "").apply(DISABLED_KEY);
    public static final ConfigBoolean ITEM_RENDER_AGGREGATION_EXPANDED = new ConfigBoolean(
            "itemRenderAggregationExpanded", false).apply(DISABLED_KEY);
    public static final ConfigInteger ITEM_AGGREGATION_THRESHOLD = new ConfigInteger(
            "itemAggregationThreshold", 2, 1, 10000, true).apply(DISABLED_KEY);
    public static final ConfigDouble ITEM_AGGREGATION_RADIUS = new ConfigDouble(
            "itemAggregationRadius", 1.0D, 0.25D, 64.0D, true).apply(DISABLED_KEY);
    public static final ConfigBoolean ITEM_AGGREGATION_MERGE_DAMAGE = new ConfigBoolean(
            "itemAggregationMergeDamage", true).apply(DISABLED_KEY);
    public static final ConfigBoolean ITEM_AGGREGATION_MERGE_ENCHANTMENTS = new ConfigBoolean(
            "itemAggregationMergeEnchantments", true).apply(DISABLED_KEY);
    public static final ConfigBoolean ITEM_AGGREGATION_MERGE_MIXED_ENCHANTMENTS = new ConfigBoolean(
            "itemAggregationMergeMixedEnchantments", true).apply(DISABLED_KEY);
    public static final ConfigInteger ITEM_AGGREGATION_SCAN_INTERVAL = new ConfigInteger(
            "itemAggregationScanInterval", 10, 1, 100, true).apply(DISABLED_KEY);
    public static final ConfigOptionList ITEM_AGGREGATION_LABEL_POSITION = new ConfigOptionList(
            "itemAggregationLabelPosition", EntityLabelPosition.TOP).apply(DISABLED_KEY);
    //#if MC >= 1.21.1
    public static final ConfigOptionList ITEM_AGGREGATION_COUNT_DISPLAY = new ConfigOptionList(
            "itemAggregationCountDisplay", AggregationCountDisplayMode.ALWAYS).apply(DISABLED_KEY);
    public static final ConfigOptionList ITEM_AGGREGATION_NAME_DISPLAY = new ConfigOptionList(
            "itemAggregationNameDisplay", ItemAggregationNameDisplayMode.ALWAYS).apply(DISABLED_KEY);
    public static final ConfigHotkey ITEM_AGGREGATION_COUNT_DISPLAY_HOTKEY = new ConfigHotkey(
            "itemAggregationCountDisplayHotkey", "").apply(DISABLED_KEY);
    //#endif
    public static final ConfigOptionList ITEM_AGGREGATION_LIST_MODE = new ConfigOptionList(
            "itemAggregationListMode", EntityAggregationListMode.NONE).apply(DISABLED_KEY);
    public static final ConfigStringList ITEM_AGGREGATION_WHITELIST = new ConfigStringList(
            "itemAggregationWhitelist", ImmutableList.of()).apply(DISABLED_KEY);
    public static final ConfigStringList ITEM_AGGREGATION_BLACKLIST = new ConfigStringList(
            "itemAggregationBlacklist", ImmutableList.of()).apply(DISABLED_KEY);
    public static final ConfigBoolean ENTITY_AGGREGATION_SEPARATE_SIZES = new ConfigBoolean(
            "entityAggregationSeparateSizes", true).apply(DISABLED_KEY);
//#endif
    public static final ConfigBooleanHotkeyed ENTITY_AGGREGATION_COUNT_ONLY = new ConfigBooleanHotkeyed(
            "entityAggregationCountOnly", false, "").apply(DISABLED_KEY);
    public static final ConfigBoolean ENTITY_RENDER_AGGREGATION_EXPANDED = new ConfigBoolean(
            "entityRenderAggregationExpanded", false).apply(DISABLED_KEY);
    public static final ConfigDouble ENTITY_AGGREGATION_RADIUS = new ConfigDouble(
            "entityAggregationRadius", 1.0D, 0.25D, 64.0D, true).apply(DISABLED_KEY);
    public static final ConfigInteger ENTITY_AGGREGATION_THRESHOLD = new ConfigInteger(
            "entityAggregationThreshold", 11, 1, 10001, true).apply(DISABLED_KEY);
    public static final ConfigInteger ENTITY_AGGREGATION_SCAN_INTERVAL = new ConfigInteger(
            "entityAggregationScanInterval", 10, 1, 100, true).apply(DISABLED_KEY);
    public static final ConfigOptionList ENTITY_AGGREGATION_LABEL_POSITION = new ConfigOptionList(
            "entityAggregationLabelPosition", EntityLabelPosition.TOP).apply(DISABLED_KEY);
    //#if MC >= 1.21.1
    public static final ConfigOptionList ENTITY_AGGREGATION_COUNT_DISPLAY = new ConfigOptionList(
            "entityAggregationCountDisplay", AggregationCountDisplayMode.ALWAYS).apply(DISABLED_KEY);
    public static final ConfigHotkey ENTITY_AGGREGATION_COUNT_DISPLAY_HOTKEY = new ConfigHotkey(
            "entityAggregationCountDisplayHotkey", "").apply(DISABLED_KEY);
    //#endif
    public static final ConfigOptionList ENTITY_AGGREGATION_LIST_MODE = new ConfigOptionList(
            "entityAggregationListMode", EntityAggregationListMode.NONE).apply(DISABLED_KEY);
    public static final ConfigStringList ENTITY_AGGREGATION_WHITELIST = new ConfigStringList(
            "entityAggregationWhitelist", ImmutableList.of()).apply(DISABLED_KEY);
    public static final ConfigStringList ENTITY_AGGREGATION_BLACKLIST = new ConfigStringList(
            "entityAggregationBlacklist", ImmutableList.of()).apply(DISABLED_KEY);
    // Kept only to read configurations written before version 14
    private static final ConfigStringList LEGACY_ENTITY_AGGREGATION_ENTITY_LIST = new ConfigStringList(
            "entityAggregationEntityList", ImmutableList.of());
    //#if MC >= 1.21.1
    public static final ConfigBooleanHotkeyed CUSTOM_BLOCK_RENDER_DISABLE = new ConfigBooleanHotkeyed("customBlockRenderDisable", false, "").apply(DISABLED_KEY);
    public static final ConfigBoolean BLOCK_RENDER_DISABLE_EXPANDED = new ConfigBoolean("blockRenderDisableExpanded", false).apply(DISABLED_KEY);
    public static final ConfigBoolean BLOCK_RENDER_HIDE_BLOCK_ENTITIES = new ConfigBoolean("blockRenderHideBlockEntities", true).apply(DISABLED_KEY);
    public static final ConfigBoolean BLOCK_RENDER_KEEP_LIGHT = new ConfigBoolean("blockRenderKeepLight", true).apply(DISABLED_KEY);
    public static final ConfigBoolean BLOCK_RENDER_HIDE_OUTLINE = new ConfigBoolean("blockRenderHideOutline", false).apply(DISABLED_KEY);
    public static final ConfigBoolean BLOCK_RENDER_HOLD_SHOW = new ConfigBoolean("blockRenderHoldShow", false).apply(DISABLED_KEY);
    public static final ConfigHotkey BLOCK_RENDER_HOLD_SHOW_HOTKEY = new ConfigHotkey("blockRenderHoldShowHotkey", "", KeybindSettings.MODIFIER_INGAME).apply(DISABLED_KEY);
    public static final ConfigOptionList BLOCK_RENDER_LIST_MODE = new ConfigOptionList(
            "blockRenderListMode", BlockRenderListMode.BLACKLIST).apply(DISABLED_KEY);
    public static final ConfigStringList BLOCK_RENDER_BLACKLIST = new ConfigStringList(
            "blockRenderBlacklist", ImmutableList.of()).apply(DISABLED_KEY);
    public static final ConfigStringList BLOCK_RENDER_WHITELIST = new ConfigStringList(
            "blockRenderWhitelist", ImmutableList.of()).apply(DISABLED_KEY);
    public static final ConfigStringList RENDER_FILTER_DATA = new ConfigStringList("renderFilterData", ImmutableList.of()).apply(DISABLED_KEY);
    public static final ConfigHotkey BLOCK_RENDER_GROUP_ADD = new ConfigHotkey("blockRenderGroupAdd", "").apply(DISABLED_KEY);
    public static final ConfigHotkey BLOCK_RENDER_GROUP_REMOVE = new ConfigHotkey("blockRenderGroupRemove", "").apply(DISABLED_KEY);
    private static final List<IConfigBase> BLOCK_RENDER_GROUP_CHILDREN = List.of(
            BLOCK_RENDER_LIST_MODE, BLOCK_RENDER_BLACKLIST, BLOCK_RENDER_WHITELIST, BLOCK_RENDER_HIDE_BLOCK_ENTITIES, BLOCK_RENDER_HIDE_OUTLINE,
            BLOCK_RENDER_KEEP_LIGHT,
            BLOCK_RENDER_HOLD_SHOW, BLOCK_RENDER_HOLD_SHOW_HOTKEY, BLOCK_RENDER_GROUP_ADD,
            BLOCK_RENDER_GROUP_REMOVE);
    //#endif
    public static final List<IConfigBase> DISABLED = List.of(
    //#if MC >= 1.21.1
            CUSTOM_BLOCK_RENDER_DISABLE,
            BLOCK_RENDER_DISABLE_EXPANDED,
            BLOCK_RENDER_LIST_MODE,
            BLOCK_RENDER_BLACKLIST, BLOCK_RENDER_WHITELIST,
            BLOCK_RENDER_KEEP_LIGHT,
            BLOCK_RENDER_HIDE_BLOCK_ENTITIES,
            BLOCK_RENDER_HIDE_OUTLINE,
            BLOCK_RENDER_HOLD_SHOW,
            BLOCK_RENDER_HOLD_SHOW_HOTKEY,
            RENDER_FILTER_DATA,
            BLOCK_RENDER_GROUP_ADD,
            BLOCK_RENDER_GROUP_REMOVE,
    //#endif
            //#if MC >= 1.21.1
            FLUID_TRANSPARENCY, FLUID_TRANSPARENCY_EXPANDED,
            FLUID_TRANSPARENCY_INSIDE,
            WATER_TRANSPARENCY_ENABLED, WATER_TRANSPARENCY,
            LAVA_TRANSPARENCY_ENABLED, LAVA_TRANSPARENCY,
            //#endif
            DISABLE_FLUID_RENDERING,
            DISABLE_NON_SOURCE_FLUID_RENDERING,
    //#if MC >= 1.21.1
            CUSTOM_ENTITY_RENDER_DISABLE, ENTITY_RENDER_DISABLE_EXPANDED,
            ENTITY_RENDER_DISABLE_MODE, ENTITY_RENDER_DISABLE_BLACKLIST, ENTITY_RENDER_DISABLE_WHITELIST,
            ENTITY_RENDER_DISABLE_MODE_HOTKEY,
            ENTITY_RENDER_HOLD_SHOW, ENTITY_RENDER_HOLD_SHOW_HOTKEY,
            ENTITY_RENDER_GROUP_ADD,
    //#endif
            ENTITY_RENDER_AGGREGATION,
            ENTITY_AGGREGATION_THRESHOLD,
            ENTITY_AGGREGATION_RADIUS,
            ENTITY_AGGREGATION_SCAN_INTERVAL,
            //#if MC >= 1.21.1
            ENTITY_AGGREGATION_COUNT_DISPLAY, ENTITY_AGGREGATION_COUNT_DISPLAY_HOTKEY,
            //#endif
            ENTITY_AGGREGATION_LABEL_POSITION,
            ENTITY_AGGREGATION_LIST_MODE,
            ENTITY_AGGREGATION_WHITELIST,
            ENTITY_AGGREGATION_BLACKLIST,
            ENTITY_AGGREGATION_COUNT_ONLY,
//#if MC >= 1.21.1
            ENTITY_AGGREGATION_SEPARATE_SIZES,
//#endif
            ENTITY_RENDER_AGGREGATION_EXPANDED
//#if MC >= 1.21.1
            , ITEM_RENDER_AGGREGATION,
            ITEM_AGGREGATION_THRESHOLD,
            ITEM_AGGREGATION_RADIUS,
            ITEM_AGGREGATION_MERGE_DAMAGE,
            ITEM_AGGREGATION_MERGE_ENCHANTMENTS,
            ITEM_AGGREGATION_MERGE_MIXED_ENCHANTMENTS,
            ITEM_AGGREGATION_SCAN_INTERVAL,
            //#if MC >= 1.21.1
            ITEM_AGGREGATION_COUNT_DISPLAY, ITEM_AGGREGATION_COUNT_DISPLAY_HOTKEY, ITEM_AGGREGATION_NAME_DISPLAY,
            //#endif
            ITEM_AGGREGATION_LABEL_POSITION,
            ITEM_AGGREGATION_LIST_MODE,
            ITEM_AGGREGATION_WHITELIST,
            ITEM_AGGREGATION_BLACKLIST,
            ITEM_RENDER_AGGREGATION_EXPANDED
//#endif
            );

    public static final List<IConfigBase> RECOMMENDED = Stream.of(List.of(
            ELYTRA_TIME_TOOLTIP,
            REPORT_ELYTRA_TIME,
            NIGHT_VISION_FADE,
            NIGHT_VISION_FADE_SECONDS,
            NIGHT_VISION_FADE_EXPANDED,
            BOAT_VIEW_360,
            BOAT_ITEM_VIEW,
            CONFIG_GROUPING_GROUP,
            CONFIG_GROUPING_EXPANDED),
            CONFIG_GROUPING_CHILDREN,
            //#if MC >= 1.21.1
            List.of(MASA_FAVORITES, MASA_FAVORITES_EXPANDED),
            MASA_FAVORITES_CHILDREN,
            List.of(MASA_BETTER_SWITCHER_EXPANDED),
            MASA_SWITCHER_CHILDREN,
            //#endif
            List.of(
            KEYBIND_PIE_MENU,
            KEYBIND_WHEEL_EXPANDED),
            KEYBIND_PIE_SETTINGS,
            List.of(KEYMAP_SETTINGS_GROUP, KEYMAP_SETTINGS_EXPANDED),
            KEYMAP_SETTINGS_CHILDREN,

            List.of(
            CLICK_AND_SEND,
            MAP_IN_SLOT,
            MAP_IN_HOTBAR,
            MAP_IN_INVENTORY,
            MAP_IN_SLOT_EXPANDED,
            SERVER_ICON_CACHE,
            SERVER_ICON_MATCH_MODE,
            SERVER_ICON_CACHE_LIMIT,
            CLEAR_SERVER_ICON_CACHE,
            TOAST_KILLER,
            SERVER_PINGER_FIX,
            CONTINGAME_IME,
            IME_SETTINGS_EXPANDED),
            IME_CHILDREN,
            List.of(
            DRAGGABLE_LISTS,
            DRAG_RESOURCE_MODE,
            DRAG_SERVER_MODE,
            DRAG_HIDE_RESOURCE_ARROWS,
            DRAG_HIDE_SERVER_ARROWS,
            DRAGGABLE_LISTS_EXPANDED,
            FAST_SCROLLING,
            FAST_SCROLLING_EXPANDED),
            FAST_SCROLLING_CHILDREN,
            List.of(
            SCREENSHOT_TO_CLIPBOARD,
            SKIP_RESOURCE_PACK_COMPATIBILITY_CHECK))
            .flatMap(list -> list.stream().map(config -> (IConfigBase) config))
            .toList();

    public static final List<IConfigBase> ALL = Stream.of(GENERIC, WAYPOINT, CREATIVE, PORTED, CLIENT, EXTENSIONS, DISABLED)
            .flatMap(List::stream)
            .distinct()
            .toList();

    public static final List<IHotkey> HOTKEYS = Stream.concat(
            Stream.of(
                    //#if MC >= 1.21.1
                    FREE_CROSSHAIR, FREE_CROSSHAIR_HOLD,
                    //#endif
    //#if MC >= 1.21.1
                    CREATIVE_SCROLL_SPEED, CREATIVE_SCROLL_SPEED_MODIFIER,
                    CREATIVE_SCROLL_SPEED_RESET,
    //#endif
    //#if MC >= 1.21.1
                    TREASURE_MAP_COORDINATES, TREASURE_MAP_COPY,
    //#endif

                    //#if MC >= 1.21.1
                    CREATIVE_SURVIVAL_REACH,
                    //#endif
                    //#if MC >= 1.21.1
                    CONTAINER_COMPARATOR_OUTPUT,
    //#if MC >= 1.21.1
                    GUI_OPACITY,
                    BETTER_ADVANCEMENTS,
    //#endif
                    //#endif
                    //#if MC >= 1.21.1
                    PLACEMENT_PREVIEW, PLACEMENT_PREVIEW_WATER, PLACEMENT_PREVIEW_LAVA,
                    //#endif
                    //#if MC >= 1.21.1
                    AUTO_OPEN_CHAT,
                    //#endif
                    //#if MC >= 1.21.1
                    JADE_LARGE_BARREL,
                    //#endif
                    //#if MC >= 1.21.1
                    MINIHUD_CONTAINER_PREVIEW_OPTIMIZATION,
                    //#endif
                    //#if MC >= 1.21.1
                    MINIHUD_PREVIEW_INDEPENDENT,
                    //#endif
                    //#if MC == 26.3
                    VOXY_EXTERNAL_STORAGE, VOXY_COMPACT_STORAGE, VOXY_SURFACE_ONLY, VOXY_PROTECT_PERIMETERS,
                    VOXY_PROTECT_BUILDS, VOXY_PREDICTION, VOXY_PREDICT_BAR, VOXY_PREDICT_TREES,
                    VOXY_PREDICT_PROGRESS, VOXY_PREDICT_THROTTLE,
                    VOXY_NUMERIC_INPUT, VOXY_MOVE_CACHE, VOXY_DELETE_CACHE,
                    //#endif
                    //#if MC >= 1.21.1
                    BETTER_REGISTRY_PICKER,
                    //#endif
                    OPEN_TOOLS,
                    GIVE_FULL_INVENTORY,
                    REPORT_ELYTRA_TIME,
                    ENABLE_WORLD_BINDING,
                    ENABLE_GIVE_FULL_INVENTORY,
                    SCREENSHOT_TO_CLIPBOARD,
                    SKIP_RESOURCE_PACK_COMPATIBILITY_CHECK,
                    ELYTRA_TIME_TOOLTIP,
                    BOAT_VIEW_360,
                    BOAT_ITEM_VIEW,
                    VOID_TRADING,
                    VOID_TRADING_EXPANDED,
                    VOID_TRADING_AUTO_DETECT_FAKE_PLAYERS,
                    VOID_TRADING_AUTO_TRADE,
                    VOID_TRADING_AUTO_OPEN,
                    VOID_TRADING_AUTO_OPEN_CANCEL,
                    VOID_TRADING_TRADE_SPECIFIED_ITEMS,
                    VOID_TRADING_AUTO_CLOSE,
                    VOID_TRADING_DROP_TRADE_ITEMS,
                    VOID_TRADING_AUTO_UNCRAFT_EMERALD_BLOCKS,
                    VOID_TRADING_QUICK_SHULKER,
    //#if MC >= 1.21.1
                    LITEMATICA_SAVE_FILTER,
                    LITEMATICA_DELETE_FILTER,
                    LITEMATICA_PASTE_FILTER,
    //#endif
                    LITEMATICA_AUTO_REFILL,
                    LITEMATICA_REFILL_SILENT,
                    LITEMATICA_REFILL_ALLOW_FAKE,
                    PRINTER_AUTO_REFILL,
                    PRINTER_REFILL_ALLOW_FAKE,
                    PRINTER_REFILL_SILENT,
                    CONFLUX_MAP_EXTENSIONS,
                    CONFLUX_MAP_EXTENSIONS_EXPANDED,
                    CONFLUX_MAP_ALL_DIMENSIONS,
                    CONFLUX_MAP_PUBLIC_WAYPOINTS,
                    CONFLUX_MAP_SHOW_BOTH_WAYPOINTS,
                    //#if MC >= 1.21.1
                    CONFLUX_MAP_WAYPOINT_COMPACT, CONFLUX_MAP_WAYPOINT_DIMENSION, CONFLUX_MAP_WAYPOINT_DISTANCE,
                    //#endif
                    CONFLUX_MAP_CLOSE_AFTER_TELEPORT,
                    CONFLUX_MAP_TEMPORARY_WAYPOINT,

                    INVENTORY_MOVE,
                    DISABLE_PAUSED_ITEM_TRAJECTORY_PREDICTION,
//#if MC >= 1.21.1
                    RANGE_FEEDING, RANGE_FEEDING_SKIP_BABIES, RANGE_FEEDING_HOLD, RANGE_FEEDING_ONCE,
                     //#if MC >= 1.21.1
                     AUTO_KELP_CLEARING, AUTO_KELP_DISABLE_ON_GUI, AUTO_KELP_ROOT_ONLY, AUTO_KELP_SELECTION_ONLY, AUTO_KELP_CUSTOM_REACH_ENABLED,
                     //#endif
    //#if MC >= 1.21.1
                    LOGGER_APPLY, LOGGER_CLEAR_NOW,
    //#endif
                    AUTO_EAT, AUTO_EAT_SOURCE_HOTKEY,
                    BETTER_BOSS_BAR, BOSS_BAR_MERGE, BOSS_BAR_SHOW_HEALTH, BOSS_BAR_COMPACT,
                    INVISIBLE_BLOCKS, INVISIBLE_SHOW_BARRIER, INVISIBLE_SHOW_LIGHT, INVISIBLE_SHOW_STRUCTURE_VOID,
                    INVISIBLE_BYPASS_TWEAKEROO_PARTICLES, INVISIBLE_HOLD_ONLY, INVISIBLE_HOLD_KEY,
                    BOSS_BAR_HOLD_ONLY, BOSS_BAR_HOLD_KEY,
                    BOSS_BAR_MERGE_DIFFERENT_HEALTH, BOSS_BAR_MERGE_SHOW_COUNT,
                    AUTO_EAT_RESTORE_SLOT, AUTO_EAT_SILENT, AUTO_EAT_PAUSE_COMBAT,
                    REMOVE_COOLDOWN_ANIMATIONS, REMOVE_ATTACK_SWING, REMOVE_INTERACT_SWING,
                    REMOVE_ITEM_COOLDOWN_OVERLAY, REMOVE_EQUIP_ANIMATION,
//#endif
//#if MC >= 1.21.1
                    ITEM_DESPAWN_TIMER,
                    //#if MC >= 1.21.1
                    ITEM_DESPAWN_DISPLAY_HOTKEY,
                    //#endif
//#endif
//#if MC >= 1.21.1
                    ENTITY_GLOW_HIGHLIGHT,
                    ENTITY_GLOW_MODE_HOTKEY,
                    BLOCK_GLOW_HIGHLIGHT,
//#endif
                     //#if MC >= 1.21.1
                     FLUID_TRANSPARENCY, WATER_TRANSPARENCY_ENABLED, LAVA_TRANSPARENCY_ENABLED,
                     //#endif
                    DISABLE_FLUID_RENDERING,
                    DISABLE_NON_SOURCE_FLUID_RENDERING,
    //#if MC >= 1.21.1
                    CUSTOM_ENTITY_RENDER_DISABLE, ENTITY_RENDER_DISABLE_MODE_HOTKEY,
    //#if MC >= 1.21.1
                    CUSTOM_BLOCK_RENDER_DISABLE,
                    BLOCK_RENDER_HOLD_SHOW_HOTKEY,
                    BLOCK_RENDER_GROUP_ADD,
                    BLOCK_RENDER_GROUP_REMOVE,
                    ENTITY_RENDER_GROUP_ADD,
    //#endif
                    ENTITY_RENDER_HOLD_SHOW, ENTITY_RENDER_HOLD_SHOW_HOTKEY,
    //#endif
                    ENTITY_RENDER_AGGREGATION,
//#if MC >= 1.21.1
                    ITEM_RENDER_AGGREGATION,
//#endif
                    ENTITY_AGGREGATION_COUNT_ONLY,
                    //#if MC >= 1.21.1
                    ENTITY_AGGREGATION_COUNT_DISPLAY_HOTKEY, ITEM_AGGREGATION_COUNT_DISPLAY_HOTKEY,
                    //#endif
                    FAST_WORLD_LOADING_SCREEN,
                    FAST_RESOURCE_PACK_LOADING_SCREEN,
                    BETTER_SAVED_HOTBARS,
                    ITEM_SEARCH_HISTORY,
                    ITEM_MANAGER_RECIPE_HISTORY,
                    CYCLE_ITEM_MANAGER_RECIPE_HISTORY_POSITION,
                    KEEP_MOD_MENU_SCROLL,
    //#if MC >= 1.21.1
                    KEEP_CONFIG_SEARCH_POSITION,
                    KEEP_CONFIG_SELECTED_TAB,
    //#if MC >= 1.21.1
                    KEEP_CREATIVE_SCREEN_POSITION,
    //#endif
    //#endif
                    COOLDOWN_AUTO_ATTACK,
                    DRAGGABLE_LISTS,
                    BRIDGING_ASSIST,
                    FAST_SCROLLING_PRIMARY_HOTKEY,
                    FAST_SCROLLING_SECONDARY_HOTKEY,
                    KEYBIND_PIE_MENU,
                    //#if MC >= 1.21.1
                    KEYMAP_SETTINGS_GROUP,
                    OPEN_KEYMAP_BROWSER,
                    //#else
                    //$$ OPEN_KEYBIND_EDITOR,
                    //$$ RELOAD_KEYBIND_DATA,
                    //$$ OPEN_KEYMAP_BROWSER,
                    //#endif

                    OPEN_CUSTOM_CONFIG_GROUPS,
                    //#if MC >= 1.21.1
                    MASA_FAVORITES,
                    OPEN_MASA_FAVORITES,
                    //#endif
                    CLICK_AND_SEND,
                    CJK_LATIN_SPACING,
                    MAP_IN_SLOT,
                    SERVER_ICON_CACHE,
                    CLEAR_SERVER_ICON_CACHE,
                    TOAST_KILLER,
                    SERVER_PINGER_FIX,
                    CONTINGAME_IME,
                    CONDENSED_CREATIVE,
                    TRIAL_CREATIVE_TAB,
                    FILL_SAFETY),
            //#if MC >= 1.21.1
            Stream.concat(PlantCenteringConfigs.HOTKEYS.stream(), io.github.halfmasa.xaerobinding.better_multiplayer.BetterMultiplayerConfig.HOTKEYS.stream())).toList();
            //#else
            //$$ PlantCenteringConfigs.HOTKEYS.stream()).toList();
            //#endif

    @Override
    public void load()
    {
        configLoaded = false;
        try
        {
            loadFromFile();
        }
        finally
        {
            configLoaded = true;
            io.github.halfmasa.xaerobinding.feature.ConfigRenderingRefresh.onConfigLoaded();
            //#if MC >= 1.21.1
            io.github.halfmasa.xaerobinding.feature.EntityRenderDisableService.reload();
            //#endif
            //#if MC >= 1.21.1
            io.github.halfmasa.xaerobinding.feature.EntityGlowService.reload();
            io.github.halfmasa.xaerobinding.feature.BlockGlowService.getInstance().reload();
            io.github.halfmasa.xaerobinding.feature.GlowRuleHotkeys.reload();
            io.github.halfmasa.xaerobinding.picker.PickerGroupHotkeys.reload();
            //#endif
        }
    }

    //#if MC >= 1.21.1
    private static boolean migrateKeepScreenPosition(JsonObject root)
    {
        if (!root.has("Ported") || !root.get("Ported").isJsonObject()) return false;
        JsonObject ported = root.getAsJsonObject("Ported");
        if (!ported.has("keepModMenuScroll")) return false;
        if (!ported.has(KEEP_SCREEN_POSITION.getName()))
            ported.add(KEEP_SCREEN_POSITION.getName(), ported.get("keepModMenuScroll").deepCopy());
        ported.remove("keepModMenuScroll");
        io.github.halfmasa.xaerobinding.feature.CustomConfigGroupStore.getInstance()
                .renameConfigReference("halfmasa", "keepModMenuScroll", KEEP_SCREEN_POSITION.getName());
        return true;
    }
    //#endif

    private void loadFromFile()
    {
        customSavesActivePathPersisted = false;
        migrateLegacyConfig();
        Path file = getHalfMasaDirectory().resolve(CONFIG_FILE_NAME);
        if (!Files.isReadable(file))
        {
            CustomSavesPath.applyLoadedSelection();
            return;
        }

        JsonElement element = parseJsonFile(file);
        if (element != null && element.isJsonObject())
        {
            JsonObject root = element.getAsJsonObject();
            //#if MC >= 1.21.1
            for (String section : List.of("Generic", "Ported"))
            {
                JsonObject category = root.getAsJsonObject(section);
                if (category != null && !category.has("masaFavoritesPosition") && category.has("masaFavoritesStarLeft"))
                    category.addProperty("masaFavoritesPosition", category.get("masaFavoritesStarLeft").getAsBoolean() ? "left" : "right");
            }
            io.github.halfmasa.xaerobinding.feature.CustomConfigGroupStore.getInstance()
                    .renameConfigReference("halfmasa", "masaFavoritesStarLeft", "masaFavoritesPosition");
            //#endif
            //#if MC >= 1.21.1
            boolean migratedScreenPosition = migrateKeepScreenPosition(root);
            //#endif
            JsonObject ported = root.getAsJsonObject("Ported");
            customSavesActivePathPersisted = ported != null && ported.has(CUSTOM_SAVES_ACTIVE_PATH.getName());
            int configVersion = root.has("ConfigVersion") ? root.get("ConfigVersion").getAsInt() : 1;
            //#if MC >= 1.21.1
            JsonObject client = root.getAsJsonObject("Client");
            if (client != null && !client.has("betterBossBar") && client.has("bossBarMerge")
                    && client.get("bossBarMerge").isJsonObject())
            {
                JsonObject legacy = client.getAsJsonObject("bossBarMerge");
                client.add("betterBossBar", legacy.deepCopy());
                client.addProperty("bossBarMerge", true);
                if (client.has("bossBarMergeExpanded")) client.add("betterBossBarExpanded", client.get("bossBarMergeExpanded").deepCopy());
                io.github.halfmasa.xaerobinding.feature.CustomConfigGroupStore.getInstance()
                        .renameConfigReference("halfmasa", "bossBarMerge", "betterBossBar");
            }
            //#endif
            if (configVersion < 5)
            {
                ConfigUtils.readConfigBase(root, "Generic", List.of(
                        ENABLE_WORLD_BINDING,
                    CUSTOM_SAVES_PATH,
                        OPEN_TOOLS));
                ConfigUtils.readConfigBase(root, "Client", List.of(
                        SCREENSHOT_TO_CLIPBOARD,
                        SKIP_RESOURCE_PACK_COMPATIBILITY_CHECK,
                        ELYTRA_TIME_TOOLTIP,
                        REPORT_ELYTRA_TIME,
                        DISABLE_PAUSED_ITEM_TRAJECTORY_PREDICTION));
            }

            //#if MC >= 1.21.1
            if (configVersion < 59 && client != null && client.get("freeCrosshair") instanceof JsonPrimitive enabled
                    && enabled.isBoolean())
            {
                JsonObject combined = new JsonObject();
                combined.add("enabled", enabled.deepCopy());
                if (client.has("freeCrosshairToggle")) combined.add("hotkey", client.get("freeCrosshairToggle").deepCopy());
                client.add("freeCrosshair", combined);
            }
            //#endif
            ConfigUtils.readConfigBase(root, "Generic", GENERIC);
            ConfigUtils.readConfigBase(root, "Waypoint", WAYPOINT_PERSISTED);
            ConfigUtils.readConfigBase(root, "Creative", CREATIVE);
            //#if MC >= 1.21.1
            if (configVersion < 59 && CREATIVE_SCROLL_SPEED_MODIFIER.getKeybind().getStringValue().equals("LEFT_ALT"))
            {
                CREATIVE_SCROLL_SPEED_MODIFIER.getKeybind().setValueFromString("LEFT_CONTROL");
                CREATIVE_SCROLL_SPEED_REQUIRE_MODIFIER.setBooleanValue(true);
            }
            //#endif
            ConfigUtils.readConfigBase(root, "Ported", PORTED);
            ConfigUtils.readConfigBase(root, "Ported", ITEM_MANAGER_RECIPE_HISTORY_CONFIGS);
            ConfigUtils.readConfigBase(root, "Ported", CONFLUX_MAP_CONFIGS); // Preserve settings before moving them to Extensions.
            ConfigUtils.readConfigBase(root, "Ported", CUSTOM_SAVES_INTERNAL);
            if (configVersion < 36)
            {
                ConfigUtils.readConfigBase(root, "Ported", List.of(LEGACY_VOID_TRADING_FAKE_PLAYER_PREFIX));
                if (VOID_TRADING_FAKE_PLAYER_NAMES.getStringValue().isBlank() &&
                        !LEGACY_VOID_TRADING_FAKE_PLAYER_PREFIX.getStringValue().isBlank())
                {
                    VOID_TRADING_FAKE_PLAYER_NAMES.setValueFromString(
                            LEGACY_VOID_TRADING_FAKE_PLAYER_PREFIX.getStringValue().trim());
                }
            }
            ConfigUtils.readConfigBase(root, "Client", CLIENT);
            ConfigUtils.readConfigBase(root, "Ported", REFILL_EXTENSION_CONFIGS); // Preserve previous settings.

            ConfigUtils.readConfigBase(root, "Extensions", EXTENSIONS);
            ConfigUtils.readConfigBase(root, "Disabled", DISABLED);
            //#if MC >= 1.21.1
            if (configVersion < 58 && root.get("Disabled") instanceof JsonObject disabled)
            {
                // Only 26.3 stored the split lists under version 57.
                if (configVersion < 57 || !disabled.has(BLOCK_RENDER_BLACKLIST.getName()))
                    io.github.halfmasa.xaerobinding.feature.renderfilter.RenderFilterController.migrateLists(disabled);
                if (!disabled.has(ITEM_AGGREGATION_NAME_DISPLAY.getName()))
                {
                    ITEM_AGGREGATION_NAME_DISPLAY.setOptionListValue(ItemAggregationNameDisplayMode.fromCount(
                            (AggregationCountDisplayMode) ITEM_AGGREGATION_COUNT_DISPLAY.getOptionListValue()));
                }
            }
            //#endif
            if (configVersion < 14)
            {
                ConfigUtils.readConfigBase(root, "Disabled", List.of(LEGACY_ENTITY_AGGREGATION_ENTITY_LIST));
                if (!LEGACY_ENTITY_AGGREGATION_ENTITY_LIST.getStrings().isEmpty())
                {
                    EntityAggregationListMode mode = (EntityAggregationListMode) ENTITY_AGGREGATION_LIST_MODE.getOptionListValue();
                    if (mode == EntityAggregationListMode.WHITELIST && ENTITY_AGGREGATION_WHITELIST.getStrings().isEmpty())
                    {
                        ENTITY_AGGREGATION_WHITELIST.setStrings(LEGACY_ENTITY_AGGREGATION_ENTITY_LIST.getStrings());
                    }
                    else if (mode == EntityAggregationListMode.BLACKLIST && ENTITY_AGGREGATION_BLACKLIST.getStrings().isEmpty())
                    {
                        ENTITY_AGGREGATION_BLACKLIST.setStrings(LEGACY_ENTITY_AGGREGATION_ENTITY_LIST.getStrings());
                    }
                }
            }

            if (configVersion < CONFIG_VERSION
                //#if MC >= 1.21.1
                || migratedScreenPosition
                //#endif
                )
            {
                //#if MC >= 1.21.1
                if (configVersion < 47)
                {
                    JsonObject disabled = root.getAsJsonObject("Disabled");
                    if (disabled != null)
                    {
                        // The old threshold meant "more than N"; preserve the
                        // trigger count when changing the UI to "at least N".
                        if (disabled.has(ENTITY_AGGREGATION_THRESHOLD.getName()))
                            ENTITY_AGGREGATION_THRESHOLD.setIntegerValue(ENTITY_AGGREGATION_THRESHOLD.getIntegerValue() + 1);
                        if (!disabled.has(ITEM_AGGREGATION_RADIUS.getName()))
                            ITEM_AGGREGATION_RADIUS.setDoubleValue(ENTITY_AGGREGATION_RADIUS.getDoubleValue());
                        if (!disabled.has(ITEM_AGGREGATION_SCAN_INTERVAL.getName()))
                            ITEM_AGGREGATION_SCAN_INTERVAL.setIntegerValue(ENTITY_AGGREGATION_SCAN_INTERVAL.getIntegerValue());
                        if (!disabled.has(ITEM_AGGREGATION_LABEL_POSITION.getName()))
                            ITEM_AGGREGATION_LABEL_POSITION.setOptionListValue(ENTITY_AGGREGATION_LABEL_POSITION.getOptionListValue());
                        if (!disabled.has(ITEM_AGGREGATION_LIST_MODE.getName()))
                        {
                            EntityAggregationListMode oldMode = (EntityAggregationListMode) ENTITY_AGGREGATION_LIST_MODE.getOptionListValue();
                            List<String> oldList = oldMode == EntityAggregationListMode.WHITELIST
                                    ? ENTITY_AGGREGATION_WHITELIST.getStrings() : ENTITY_AGGREGATION_BLACKLIST.getStrings();
                            boolean listed = oldList.stream().map(String::trim).anyMatch("minecraft:item"::equals);
                            boolean allowed = oldMode == EntityAggregationListMode.NONE
                                    || (oldMode == EntityAggregationListMode.WHITELIST ? listed : !listed);
                            ITEM_AGGREGATION_LIST_MODE.setOptionListValue(allowed
                                    ? EntityAggregationListMode.NONE : EntityAggregationListMode.WHITELIST);
                        }
                    }
                }
                //#endif
                //#if MC >= 1.21.1
                if (configVersion < 42)
                {
                    KEYMAP_SETTINGS_GROUP.setBooleanValue(true);
                    KEYMAP_RELEASE_CONFIRM.setBooleanValue(false);
                    KEYMAP_BINDING_MODE.setOptionListValue(KeymapBindingMode.VIRTUAL);
                    if (ported != null && ported.has(OPEN_KEYMAP_BROWSER.getName()))
                    {
                        OPEN_KEYMAP_BROWSER.setValueFromJsonElement(ported.get(OPEN_KEYMAP_BROWSER.getName()));
                        KEYMAP_SETTINGS_GROUP.getKeybind().setValueFromString(OPEN_KEYMAP_BROWSER.getStringValue());
                    }
                }
                //#endif
                if (configVersion == 25)
                {
                    FAST_SCROLLING.setBooleanValue(false);
                    if (FAST_SCROLLING_PRIMARY_MULTIPLIER.getIntegerValue() == 3)
                    {
                        FAST_SCROLLING_PRIMARY_MULTIPLIER.setIntegerValue(2);
                    }
                    if (FAST_SCROLLING_SECONDARY_MULTIPLIER.getIntegerValue() == 8)
                    {
                        FAST_SCROLLING_SECONDARY_MULTIPLIER.setIntegerValue(6);
                    }
                }
                if (configVersion < 34)
                {
                    PlantCenteringConfigs.CENTER_PLANT_MODELS.setBooleanValue(false);
                    for (IConfigBase config : PlantCenteringConfigs.CHILDREN)
                    {
                        ((ConfigBooleanHotkeyed) config).setBooleanValue(true);
                    }
                }
                if (configVersion < 35)
                {
                    KEYBIND_IGNORED_KEYS.setValueFromString(migrateIgnoredKeyCodes(
                            KEYBIND_IGNORED_KEYS.getStringValue()));
                }
                //#if MC >= 1.21.1
                if (configVersion < 41)
                {
                    // Expand only the previous defaults; preserve user-edited ignored lists.
                    KEYBIND_IGNORED_KEYS.setValueFromString(
                            io.github.halfmasa.xaerobinding.feature.IgnoredKeySelection.migrateDefaults(
                                    KEYBIND_IGNORED_KEYS.getStringValue()));
                }
                //#endif
                if (configVersion < 21)
                {
                    KeybindSettings current = CYCLE_ITEM_MANAGER_RECIPE_HISTORY_POSITION.getKeybind().getSettings();
                    CYCLE_ITEM_MANAGER_RECIPE_HISTORY_POSITION.getKeybind().setSettings(KeybindSettings.create(
                            KeybindSettings.Context.ANY,
                            current.getActivateOn(),
                            current.getAllowExtraKeys(),
                            current.isOrderSensitive(),
                            current.isExclusive(),
                            current.shouldCancel(),
                            current.getAllowEmpty()));
                }
                if (configVersion < 20)
                {
                    ConfigUtils.readConfigBase(root, "Creative", List.of(LEGACY_ITEM_MANAGER_SEARCH_HISTORY));
                    ConfigUtils.readConfigBase(root, "Ported", List.of(LEGACY_ITEM_MANAGER_SEARCH_HISTORY));
                    if (LEGACY_ITEM_MANAGER_SEARCH_HISTORY.getBooleanValue())
                    {
                        ITEM_MANAGER_RECIPE_HISTORY.setBooleanValue(true);
                    }
                }
                if (configVersion < 4)
                {
                    disableNewFeaturesByDefault();
                }
                //#if MC >= 1.21.1
                if (configVersion < 56)
                {
                    io.github.halfmasa.xaerobinding.feature.EntityGlowRule.migrateSplitRules();
                    if (ENTITY_GLOW_HIGHLIGHT.getBooleanValue()
                            && io.github.halfmasa.xaerobinding.feature.EntityGlowRule.loadRules(true).stream()
                                    .anyMatch(io.github.halfmasa.xaerobinding.feature.EntityGlowRule::enabled))
                    {
                        BLOCK_GLOW_HIGHLIGHT.setBooleanValue(true);
                    }
                }
                //#endif
                this.save();
                XaeroWorldBinding.LOGGER.info("Migrated halfmasa config to version {}", CONFIG_VERSION);
            }

            String configuredHotkey = OPEN_TOOLS.getStringValue().replace(" ", "");
            if (configuredHotkey.equalsIgnoreCase("LEFT_ALT,X"))
            {
                OPEN_TOOLS.setValueFromString("X,H");
            }
        }
        else
        {
            XaeroWorldBinding.LOGGER.error("Failed to parse config file {}", file.toAbsolutePath());
        }
        CustomSavesPath.applyLoadedSelection();
    }

    private static String migrateIgnoredKeyCodes(String value)
    {
        StringBuilder migrated = new StringBuilder();
        for (String token : value.split("[,;\\s]+"))
        {
            if (token.isBlank())
            {
                continue;
            }
            try
            {
                int code = InputCompat.layoutKeyCode(Integer.parseInt(token));
                if (migrated.length() > 0)
                {
                    migrated.append(',');
                }
                migrated.append(code);
            }
            catch (NumberFormatException ignored)
            {
                if (migrated.length() > 0)
                {
                    migrated.append(',');
                }
                migrated.append(token);
            }
        }
        return migrated.toString();
    }


    public static boolean isConfigLoaded()
    {
        return configLoaded;
    }

    @Override
    public void save()
    {
        Path directory = getHalfMasaDirectory();
        FileUtils.createDirectoriesIfMissing(directory);

        JsonObject root = new JsonObject();
        root.addProperty("ConfigVersion", CONFIG_VERSION);
        ConfigUtils.writeConfigBase(root, "Generic", GENERIC);
        ConfigUtils.writeConfigBase(root, "Waypoint", WAYPOINT_PERSISTED);
        ConfigUtils.writeConfigBase(root, "Creative", CREATIVE);
        ConfigUtils.writeConfigBase(root, "Ported", PORTED);
        ConfigUtils.writeConfigBase(root, "Ported", CUSTOM_SAVES_INTERNAL);
        ConfigUtils.writeConfigBase(root, "Client", CLIENT);
        ConfigUtils.writeConfigBase(root, "Extensions", EXTENSIONS);
        ConfigUtils.writeConfigBase(root, "Disabled", DISABLED);
        Path file = directory.resolve(CONFIG_FILE_NAME);
        if (!writeJsonToFile(root, file))
        {
            XaeroWorldBinding.LOGGER.error("Failed to write config file {}", file.toAbsolutePath());
        }
        customSavesActivePathPersisted = true;
    }

    public static boolean hasPersistedCustomSavesActivePath()
    {
        return customSavesActivePathPersisted;
    }

    private static Path getConfigDirectory()
    {
        //#if MC > 1.21.10
        return FileUtils.getConfigDirectory();
        //#else
        //$$ return FileUtils.getConfigDirectoryAsPath();
        //#endif
    }

    public static Path getHalfMasaDirectory()
    {
        return getConfigDirectory().resolve(CONFIG_DIRECTORY_NAME);
    }

    public static List<IConfigBase> getPortedView()
    {
        return keepRelatedConfigsTogether(groupedPortedView());
    }

    public static List<IConfigBase> getClientView()
    {
        return keepRelatedConfigsTogether(visibleConfigs(CLIENT));
    }

    public static List<IConfigBase> getAllView()
    {
        List<IConfigBase> generic = visibleConfigs(GENERIC);
        List<IConfigBase> configs = Stream.of(generic, getWaypointView(), getCreativeView(), getPortedView(), getClientView(), getExtensionsView(), getDisabledView())
                .flatMap(List::stream)
                .distinct()
                .toList();
        return keepRelatedConfigsTogether(configs);
    }

    public static List<IConfigBase> getCustomGroupCandidates()
    {
        return ALL.stream()
                .filter(config -> !(config instanceof ConfigGroupHeader))
                .filter(config -> !config.getName().endsWith("Expanded"))
                //#if MC >= 1.21.1
                .filter(config -> config != RENDER_FILTER_DATA)
                //#endif
    //#if MC >= 1.21.1
                .filter(config -> config != ENTITY_GLOW_RULES && config != BLOCK_GLOW_RULES)
    //#endif
                .toList();
    }

    public static List<IConfigBase> getBuiltInExpansionParents()
    {
        java.util.LinkedHashSet<IConfigBase> parents = new java.util.LinkedHashSet<>();
        for (IConfigBase config : ALL)
        {
            IConfigBase parent = getExpansionParent(config);
            if (parent != null)
            {
                parents.add(parent);
            }
        }
        return List.copyOf(parents);
    }

    public static List<IConfigBase> getRecommendedView()
    {
        return keepRelatedConfigsTogether(visibleConfigs(RECOMMENDED));
    }

    public static List<IConfigBase> getExtensionsView()
    {
        List<IConfigBase> waypointConfigs = getWaypointView();
        return keepRelatedConfigsTogether(Stream.concat(
                waypointConfigs.stream(),
                visibleConfigs(EXTENSIONS).stream())
                .toList());
    }

    public static List<IConfigBase> getDisabledView()
    {
        return keepRelatedConfigsTogether(visibleConfigs(DISABLED));
    }

    public static List<IConfigBase> getWaypointView()
    {
        return keepRelatedConfigsTogether(
                groupedView(WAYPOINT, WAYPOINT_SHARING_GROUP, Configs::isWaypointSharingChild));
    }

    public static List<IConfigBase> getCreativeView()
    {
        return keepRelatedConfigsTogether(visibleConfigs(Stream.concat(
                CREATIVE.stream(),
                Stream.concat(
                        Stream.of(CONDENSED_CREATIVE, CONDENSED_CREATIVE_EXPANDED),
                        CONDENSED_CREATIVE_CHILDREN.stream()))
                .toList()));
    }

    private static List<IConfigBase> keepSavesRelatedConfigsTogether(List<IConfigBase> configs)
    {
        return keepConfigsTogether(configs, SAVES_RELATED_CONFIGS);
    }

    private static List<IConfigBase> keepRelatedConfigsTogether(List<IConfigBase> configs)
    {
        return keepConfigsTogether(keepSavesRelatedConfigsTogether(configs), RECORD_RELATED_CONFIGS);
    }

    private static List<IConfigBase> keepConfigsTogether(
            List<IConfigBase> configs, List<IConfigBase> relatedConfigs)
    {
        java.util.ArrayList<IConfigBase> result = new java.util.ArrayList<>();
        boolean inserted = false;
        for (IConfigBase config : configs)
        {
            if (relatedConfigs.contains(config))
            {
                if (!inserted)
                {
                    relatedConfigs.stream()
                            .filter(configs::contains)
                            .forEach(result::add);
                    inserted = true;
                }
            }
            else
            {
                result.add(config);
            }
        }
        return List.copyOf(result);
    }

    public static ConfigBoolean getExpansionConfig(IConfigBase config)
    {
        //#if MC == 26.3
        if (config == VOXY_GROUP) return VOXY_EXPANDED;
        //#endif
        //#if MC >= 1.21.1
        if (config == FREE_CROSSHAIR) return FREE_CROSSHAIR_EXPANDED;
        if (config == AUTO_LOGGER_SUBSCRIPTION) return LOGGER_EXPANDED;
        //#endif
        //#if MC >= 1.21.1
        if (config == BETTER_REGISTRY_PICKER) return REGISTRY_PICKER_EXPANDED;
        if (config == ALL_MODE_HUD) return ALL_MODE_HUD_EXPANDED;
        if (config == CONTAINER_COMPARATOR_OUTPUT) return CONTAINER_COMPARATOR_EXPANDED;
    //#if MC >= 1.21.1
        if (config == GUI_OPACITY) return GUI_OPACITY_EXPANDED;
        if (config == BETTER_ADVANCEMENTS) return ADVANCEMENTS_EXPANDED;
    //#endif
    //#if MC >= 1.21.1
        if (config == TREASURE_MAP_COORDINATES) return TREASURE_MAP_EXPANDED;
    //#endif

        //#endif
        //#if MC >= 1.21.1
        if (config == FLUID_TRANSPARENCY) return FLUID_TRANSPARENCY_EXPANDED;
        if (config == CUSTOM_BLOCK_RENDER_DISABLE) return BLOCK_RENDER_DISABLE_EXPANDED;
        //#endif
        //#if MC >= 1.21.1
        if (config == BETTER_WORLD_SAVES) return CUSTOM_SAVES_PATHS_EXPANDED;
        //#endif
        //#if MC >= 1.21.1
        if (config == io.github.halfmasa.xaerobinding.better_multiplayer.BetterMultiplayerConfig.ENABLED)
            return io.github.halfmasa.xaerobinding.better_multiplayer.BetterMultiplayerConfig.EXPANDED;
        //#endif
    //#if MC >= 1.21.1
        if (config == AUTO_OPEN_CHAT) return AUTO_OPEN_CHAT_EXPANDED;
    //#endif
    //#if MC >= 1.21.1
        if (config == CUSTOM_ENTITY_RENDER_DISABLE) return ENTITY_RENDER_DISABLE_EXPANDED;
        //#if MC >= 1.21.1
        if (config == AUTO_KELP_CLEARING) return AUTO_KELP_EXPANDED;
        //#endif
        if (config == AUTO_EAT) return AUTO_EAT_EXPANDED;
        //#if MC >= 1.21.1
        if (config == PLACEMENT_PREVIEW) return PLACEMENT_PREVIEW_EXPANDED;
        if (config == PLACEMENT_PREVIEW_FLUID) return PLACEMENT_PREVIEW_FLUID_EXPANDED;
        //#endif
        if (config == RANGE_FEEDING) return RANGE_FEEDING_EXPANDED;
        if (config == BETTER_BOSS_BAR) return BETTER_BOSS_BAR_EXPANDED;
        if (config == BOSS_BAR_MERGE) return BOSS_BAR_MERGE_EXPANDED;
        if (config == INVISIBLE_BLOCKS) return INVISIBLE_BLOCKS_EXPANDED;
        if (config == REMOVE_COOLDOWN_ANIMATIONS) return REMOVE_COOLDOWN_EXPANDED;
    //#endif
    //#if MC >= 1.21.1
        if (config == ITEM_DESPAWN_TIMER) return ITEM_DESPAWN_EXPANDED;
    //#endif
    //#if MC >= 1.21.1
        if (config == ENTITY_GLOW_HIGHLIGHT) return ENTITY_GLOW_EXPANDED;
        if (config == BLOCK_GLOW_HIGHLIGHT) return BLOCK_GLOW_EXPANDED;
    //#endif
    //#if MC >= 1.21.1
        if (config == KEEP_MOD_MENU_SCROLL) return KEEP_CONFIG_POSITION_EXPANDED;
    //#endif
        if (config == KEYBIND_PIE_MENU) return KEYBIND_WHEEL_EXPANDED;
        if (config == CONFIG_GROUPING_GROUP) return CONFIG_GROUPING_EXPANDED;
        //#if MC >= 1.21.1
        if (config == MASA_FAVORITES) return MASA_FAVORITES_EXPANDED;
        if (config == MASA_BETTER_SWITCHER) return MASA_BETTER_SWITCHER_EXPANDED;
        //#endif
        if (config == KEYMAP_SETTINGS_GROUP) return KEYMAP_SETTINGS_EXPANDED;
        if (config == NIGHT_VISION_FADE) return NIGHT_VISION_FADE_EXPANDED;
        if (config == VOID_TRADING) return VOID_TRADING_EXPANDED;
    //#if MC >= 1.21.1
        if (config == LITEMATICA_SAVE_FILTER) return LITEMATICA_SAVE_FILTER_EXPANDED;
        if (config == LITEMATICA_DELETE_FILTER) return LITEMATICA_DELETE_FILTER_EXPANDED;
        if (config == LITEMATICA_PASTE_FILTER) return LITEMATICA_PASTE_FILTER_EXPANDED;
    //#endif
        if (config == LITEMATICA_AUTO_REFILL) return LITEMATICA_REFILL_EXPANDED;
        if (config == PRINTER_AUTO_REFILL) return PRINTER_REFILL_EXPANDED;
        if (config == CONFLUX_MAP_EXTENSIONS) return CONFLUX_MAP_EXTENSIONS_EXPANDED;

        if (config == FAST_SCROLLING) return FAST_SCROLLING_EXPANDED;
        if (config == CJK_LATIN_SPACING) return CJK_LATIN_SPACING_EXPANDED;
        if (config == BRIDGING_ASSIST) return BRIDGING_EXPANDED;
        if (config == CONTINGAME_IME) return IME_SETTINGS_EXPANDED;
        if (config == ENABLE_GIVE_FULL_INVENTORY) return GIVE_FULL_INVENTORY_EXPANDED;
        if (config == WAYPOINT_SHARING_GROUP) return WAYPOINT_SHARING_EXPANDED;
        if (config == MAP_IN_SLOT) return MAP_IN_SLOT_EXPANDED;
        if (config == DRAGGABLE_LISTS) return DRAGGABLE_LISTS_EXPANDED;
        if (config == ENTITY_RENDER_AGGREGATION) return ENTITY_RENDER_AGGREGATION_EXPANDED;
        //#if MC >= 1.21.1
        if (config == ITEM_RENDER_AGGREGATION) return ITEM_RENDER_AGGREGATION_EXPANDED;
        //#endif
        if (config == CONDENSED_CREATIVE) return CONDENSED_CREATIVE_EXPANDED;
        //#if MC >= 1.21.1
        if (config == CREATIVE_SCROLL_SPEED) return CREATIVE_SCROLL_SPEED_EXPANDED;
        //#endif
        if (config == ITEM_SEARCH_HISTORY) return ITEM_SEARCH_HISTORY_EXPANDED;
        if (config == ITEM_MANAGER_RECIPE_HISTORY) return ITEM_MANAGER_RECIPE_HISTORY_EXPANDED;
        if (config == PlantCenteringConfigs.CENTER_PLANT_MODELS) return PlantCenteringConfigs.CENTER_PLANT_MODELS_EXPANDED;
        return null;
    }

    public static boolean isExpandedChild(IConfigBase config)
    {
        return
                //#if MC == 26.3
                VOXY_CHILDREN.contains(config) ||
                //#endif
                //#if MC >= 1.21.1
                FREE_CROSSHAIR_CHILDREN.contains(config) || LOGGER_CHILDREN.contains(config) ||
                //#endif
                //#if MC >= 1.21.1
                io.github.halfmasa.xaerobinding.better_multiplayer.BetterMultiplayerConfig.CHILDREN.contains(config) ||
                //#endif
    //#if MC >= 1.21.1
                //#if MC >= 1.21.1
                config == REGISTRY_PICKER_ENTITY_MODELS ||
                config == REGISTRY_PICKER_ENTRY_TOGGLE || config == REGISTRY_PICKER_GROUPS ||
                ALL_MODE_HUD_CHILDREN.contains(config) || CONTAINER_COMPARATOR_CHILDREN.contains(config) ||
    //#if MC >= 1.21.1
                GUI_OPACITY_CHILDREN.contains(config) ||
                ADVANCEMENTS_CHILDREN.contains(config) ||
    //#endif
    //#if MC >= 1.21.1
                TREASURE_MAP_CHILDREN.contains(config) ||
    //#endif

                //#endif
                //#if MC >= 1.21.1
                FLUID_TRANSPARENCY_CHILDREN.contains(config) ||
                BLOCK_RENDER_GROUP_CHILDREN.contains(config) ||
                //#endif
                ENTITY_RENDER_DISABLE_CHILDREN.contains(config) ||
                //#if MC >= 1.21.1
                AUTO_KELP_CHILDREN.contains(config) ||
                //#endif
                AUTO_EAT_CHILDREN.contains(config) ||
                //#if MC >= 1.21.1
                PLACEMENT_PREVIEW_CHILDREN.contains(config) || PLACEMENT_PREVIEW_FLUID_CHILDREN.contains(config) ||
                //#endif
                RANGE_FEEDING_CHILDREN.contains(config) ||
                BETTER_BOSS_BAR_CHILDREN.contains(config) ||
                BOSS_BAR_MERGE_CHILDREN.contains(config) ||
                INVISIBLE_BLOCK_CHILDREN.contains(config) || REMOVE_COOLDOWN_CHILDREN.contains(config) ||
    //#endif
    //#if MC >= 1.21.1
                ITEM_DESPAWN_CHILDREN.contains(config) ||
    //#endif
    //#if MC >= 1.21.1
                ENTITY_GLOW_CHILDREN.contains(config) ||
                BLOCK_GLOW_CHILDREN.contains(config) ||
    //#endif
    //#if MC >= 1.21.1
                KEEP_CONFIG_POSITION_CHILDREN.contains(config) ||
    //#endif
                KEYBIND_PIE_SETTINGS.contains(config) ||
                CONFIG_GROUPING_CHILDREN.contains(config) ||
                //#if MC >= 1.21.1
                MASA_FAVORITES_CHILDREN.contains(config) ||
                MASA_SWITCHER_CHILDREN.contains(config) ||
                //#endif
                KEYMAP_SETTINGS_CHILDREN.contains(config) ||
                config == NIGHT_VISION_FADE_SECONDS ||
                isVoidTradingChild(config) ||
    //#if MC >= 1.21.1
                LITEMATICA_SAVE_FILTER_CHILDREN.contains(config) || LITEMATICA_DELETE_FILTER_CHILDREN.contains(config) ||
                LITEMATICA_PASTE_FILTER_CHILDREN.contains(config) ||
    //#endif
                LITEMATICA_REFILL_CHILDREN.contains(config) || PRINTER_REFILL_CHILDREN.contains(config) ||
                isConfluxMapExtensionChild(config) ||

                FAST_SCROLLING_CHILDREN.contains(config) ||
                CJK_LATIN_SPACING_CHILDREN.contains(config) ||
                BRIDGING_CHILDREN.contains(config) ||
                IME_CHILDREN.contains(config) ||
                isMapServerChild(config) ||
                config == GIVE_FULL_INVENTORY || config == BUNDLE_FILL || config == FILL_SAFETY ||
                isWaypointSharingChild(config) || isDraggableChild(config) ||
                isEntityAggregationChild(config) ||
                //#if MC >= 1.21.1
                isItemAggregationChild(config) ||
                //#endif
                CONDENSED_CREATIVE_CHILDREN.contains(config) ||
                //#if MC >= 1.21.1
                CREATIVE_SCROLL_SPEED_CHILDREN.contains(config) ||
                //#endif
                ITEM_SEARCH_HISTORY_CHILDREN.contains(config) ||
                ITEM_MANAGER_RECIPE_HISTORY_CHILDREN.contains(config) ||
                PLANT_CENTERING_CHILDREN.contains(config);
    }

    public static IConfigBase getExpansionParent(IConfigBase config)
    {
        //#if MC == 26.3
        if (VOXY_CHILDREN.contains(config)) return VOXY_GROUP;
        //#endif
        //#if MC >= 1.21.1
        if (FREE_CROSSHAIR_CHILDREN.contains(config)) return FREE_CROSSHAIR;
        if (LOGGER_CHILDREN.contains(config)) return AUTO_LOGGER_SUBSCRIPTION;
        //#endif
        //#if MC >= 1.21.1
        if (config == REGISTRY_PICKER_ENTITY_MODELS) return BETTER_REGISTRY_PICKER;
        if (config == REGISTRY_PICKER_ENTRY_TOGGLE || config == REGISTRY_PICKER_GROUPS) return BETTER_REGISTRY_PICKER;
        if (ALL_MODE_HUD_CHILDREN.contains(config)) return ALL_MODE_HUD;
        if (CONTAINER_COMPARATOR_CHILDREN.contains(config)) return CONTAINER_COMPARATOR_OUTPUT;
    //#if MC >= 1.21.1
        if (GUI_OPACITY_CHILDREN.contains(config)) return GUI_OPACITY;
        if (ADVANCEMENTS_CHILDREN.contains(config)) return BETTER_ADVANCEMENTS;
    //#endif
    //#if MC >= 1.21.1
        if (TREASURE_MAP_CHILDREN.contains(config)) return TREASURE_MAP_COORDINATES;
    //#endif

        //#endif
        //#if MC >= 1.21.1
        if (FLUID_TRANSPARENCY_CHILDREN.contains(config)) return FLUID_TRANSPARENCY;
        if (BLOCK_RENDER_GROUP_CHILDREN.contains(config)) return CUSTOM_BLOCK_RENDER_DISABLE;
        //#endif
        //#if MC >= 1.21.1
        if (isWorldSaveManagementChild(config)) return BETTER_WORLD_SAVES;
        //#endif
        //#if MC >= 1.21.1
        if (io.github.halfmasa.xaerobinding.better_multiplayer.BetterMultiplayerConfig.CHILDREN.contains(config))
            return io.github.halfmasa.xaerobinding.better_multiplayer.BetterMultiplayerConfig.ENABLED;
        //#endif
    //#if MC >= 1.21.1
        if (config == AUTO_OPEN_CHAT_STOP_MESSAGES || config == AUTO_OPEN_CHAT_RESTORE_POINTER) return AUTO_OPEN_CHAT;
    //#endif
    //#if MC >= 1.21.1
        if (ENTITY_RENDER_DISABLE_CHILDREN.contains(config)) return CUSTOM_ENTITY_RENDER_DISABLE;
        //#if MC >= 1.21.1
        if (AUTO_KELP_CHILDREN.contains(config)) return AUTO_KELP_CLEARING;
        //#endif
        if (AUTO_EAT_CHILDREN.contains(config)) return AUTO_EAT;
        //#if MC >= 1.21.1
        if (PLACEMENT_PREVIEW_FLUID_CHILDREN.contains(config)) return PLACEMENT_PREVIEW_FLUID;
        if (PLACEMENT_PREVIEW_CHILDREN.contains(config)) return PLACEMENT_PREVIEW;
        //#endif
        if (RANGE_FEEDING_CHILDREN.contains(config)) return RANGE_FEEDING;
        if (BETTER_BOSS_BAR_CHILDREN.contains(config)) return BETTER_BOSS_BAR;
        if (BOSS_BAR_MERGE_CHILDREN.contains(config)) return BOSS_BAR_MERGE;
        if (INVISIBLE_BLOCK_CHILDREN.contains(config)) return INVISIBLE_BLOCKS;
        if (REMOVE_COOLDOWN_CHILDREN.contains(config)) return REMOVE_COOLDOWN_ANIMATIONS;
    //#endif
    //#if MC >= 1.21.1
        if (ITEM_DESPAWN_CHILDREN.contains(config)) return ITEM_DESPAWN_TIMER;
    //#endif
    //#if MC >= 1.21.1
        if (ENTITY_GLOW_CHILDREN.contains(config)) return ENTITY_GLOW_HIGHLIGHT;
        if (BLOCK_GLOW_CHILDREN.contains(config)) return BLOCK_GLOW_HIGHLIGHT;
    //#endif
    //#if MC >= 1.21.1
        if (KEEP_CONFIG_POSITION_CHILDREN.contains(config)) return KEEP_MOD_MENU_SCROLL;
    //#endif
        if (KEYBIND_PIE_SETTINGS.contains(config)) return KEYBIND_PIE_MENU;
        if (CONFIG_GROUPING_CHILDREN.contains(config)) return CONFIG_GROUPING_GROUP;
        //#if MC >= 1.21.1
        if (MASA_FAVORITES_CHILDREN.contains(config)) return MASA_FAVORITES;
        if (MASA_SWITCHER_CHILDREN.contains(config)) return MASA_BETTER_SWITCHER;
        //#endif
        if (KEYMAP_SETTINGS_CHILDREN.contains(config)) return KEYMAP_SETTINGS_GROUP;
        if (config == NIGHT_VISION_FADE_SECONDS) return NIGHT_VISION_FADE;
        if (isVoidTradingChild(config)) return VOID_TRADING;
    //#if MC >= 1.21.1
        if (LITEMATICA_SAVE_FILTER_CHILDREN.contains(config)) return LITEMATICA_SAVE_FILTER;
        if (LITEMATICA_DELETE_FILTER_CHILDREN.contains(config)) return LITEMATICA_DELETE_FILTER;
        if (LITEMATICA_PASTE_FILTER_CHILDREN.contains(config)) return LITEMATICA_PASTE_FILTER;
    //#endif
        if (LITEMATICA_REFILL_CHILDREN.contains(config)) return LITEMATICA_AUTO_REFILL;
        if (PRINTER_REFILL_CHILDREN.contains(config)) return PRINTER_AUTO_REFILL;
        if (isConfluxMapExtensionChild(config)) return CONFLUX_MAP_EXTENSIONS;

        if (FAST_SCROLLING_CHILDREN.contains(config)) return FAST_SCROLLING;
        if (CJK_LATIN_SPACING_CHILDREN.contains(config)) return CJK_LATIN_SPACING;
        if (BRIDGING_CHILDREN.contains(config)) return BRIDGING_ASSIST;
        if (IME_CHILDREN.contains(config)) return CONTINGAME_IME;
        if (isMapServerChild(config)) return MAP_IN_SLOT;
        if (config == GIVE_FULL_INVENTORY || config == BUNDLE_FILL || config == FILL_SAFETY) return ENABLE_GIVE_FULL_INVENTORY;
        if (isWaypointSharingChild(config)) return WAYPOINT_SHARING_GROUP;
        if (isDraggableChild(config)) return DRAGGABLE_LISTS;
        if (isEntityAggregationChild(config)) return ENTITY_RENDER_AGGREGATION;
        //#if MC >= 1.21.1
        if (isItemAggregationChild(config)) return ITEM_RENDER_AGGREGATION;
        //#endif
        if (CONDENSED_CREATIVE_CHILDREN.contains(config)) return CONDENSED_CREATIVE;
        //#if MC >= 1.21.1
        if (CREATIVE_SCROLL_SPEED_CHILDREN.contains(config)) return CREATIVE_SCROLL_SPEED;
        //#endif
        if (ITEM_SEARCH_HISTORY_CHILDREN.contains(config)) return ITEM_SEARCH_HISTORY;
        if (ITEM_MANAGER_RECIPE_HISTORY_CHILDREN.contains(config)) return ITEM_MANAGER_RECIPE_HISTORY;
        if (PLANT_CENTERING_CHILDREN.contains(config)) return PlantCenteringConfigs.CENTER_PLANT_MODELS;
        return null;
    }

    public static List<IConfigBase> getExpansionChildren(IConfigBase config)
    {
        return ALL.stream()
                .filter(candidate -> getExpansionParent(candidate) == config)
                .toList();
    }

    private static List<IConfigBase> visibleConfigs(List<IConfigBase> configs)
    {
        if (CUSTOM_CONFIG_GROUPS.getBooleanValue())
        {
            return configs.stream()
                    .filter(config -> !(config instanceof ConfigGroupHeader))
                    .filter(config -> !config.getName().endsWith("Expanded"))
                //#if MC >= 1.21.1
                .filter(config -> config != RENDER_FILTER_DATA)
                //#endif
    //#if MC >= 1.21.1
                    .filter(config -> config != ENTITY_GLOW_RULES && config != BLOCK_GLOW_RULES)
    //#endif
                    .toList();
        }
        return configs.stream()
                //#if MC >= 1.21.1
                .filter(config -> config != io.github.halfmasa.xaerobinding.better_multiplayer.BetterMultiplayerConfig.EXPANDED)
                .filter(config -> !io.github.halfmasa.xaerobinding.better_multiplayer.BetterMultiplayerConfig.CHILDREN.contains(config)
                        || io.github.halfmasa.xaerobinding.better_multiplayer.BetterMultiplayerConfig.EXPANDED.getBooleanValue())
                //#endif
    //#if MC >= 1.21.1
                .filter(config -> config != AUTO_OPEN_CHAT_EXPANDED)
                .filter(config -> config != AUTO_OPEN_CHAT_STOP_MESSAGES && config != AUTO_OPEN_CHAT_RESTORE_POINTER
                        || AUTO_OPEN_CHAT_EXPANDED.getBooleanValue())
    //#endif
    //#if MC >= 1.21.1
                //#if MC >= 1.21.1
                .filter(config -> config != REGISTRY_PICKER_EXPANDED)
                .filter(config -> config != REGISTRY_PICKER_ENTITY_MODELS || REGISTRY_PICKER_EXPANDED.getBooleanValue())
                .filter(config -> config != REGISTRY_PICKER_ENTRY_TOGGLE || REGISTRY_PICKER_EXPANDED.getBooleanValue())
                .filter(config -> config != REGISTRY_PICKER_GROUPS || REGISTRY_PICKER_EXPANDED.getBooleanValue())
                .filter(config -> config != ALL_MODE_HUD_EXPANDED && config != CONTAINER_COMPARATOR_EXPANDED)
                .filter(config -> !ALL_MODE_HUD_CHILDREN.contains(config) || ALL_MODE_HUD_EXPANDED.getBooleanValue())
                .filter(config -> !CONTAINER_COMPARATOR_CHILDREN.contains(config) || CONTAINER_COMPARATOR_EXPANDED.getBooleanValue())
    //#if MC >= 1.21.1
                .filter(config -> config != GUI_OPACITY_EXPANDED)
                .filter(config -> !GUI_OPACITY_CHILDREN.contains(config) || GUI_OPACITY_EXPANDED.getBooleanValue())
                .filter(config -> config != ADVANCEMENTS_EXPANDED)
                .filter(config -> !ADVANCEMENTS_CHILDREN.contains(config) || ADVANCEMENTS_EXPANDED.getBooleanValue())
    //#endif
    //#if MC >= 1.21.1
                .filter(config -> config != TREASURE_MAP_EXPANDED)
                .filter(config -> !TREASURE_MAP_CHILDREN.contains(config) || TREASURE_MAP_EXPANDED.getBooleanValue())
    //#endif

                //#endif
                //#if MC >= 1.21.1
                .filter(config -> config != AUTO_KELP_EXPANDED)
                .filter(config -> !AUTO_KELP_CHILDREN.contains(config) || AUTO_KELP_EXPANDED.getBooleanValue())
                //#endif
                //#if MC >= 1.21.1
                .filter(config -> config != LOGGER_EXPANDED && config != FREE_CROSSHAIR_EXPANDED)
                .filter(config -> !FREE_CROSSHAIR_CHILDREN.contains(config) || FREE_CROSSHAIR_EXPANDED.getBooleanValue())
                //#endif
                //#if MC >= 1.21.1
                .filter(config -> !LOGGER_CHILDREN.contains(config) || LOGGER_EXPANDED.getBooleanValue())
                //#endif
                .filter(config -> config != AUTO_EAT_EXPANDED)
                //#if MC >= 1.21.1
                .filter(config -> config != PLACEMENT_PREVIEW_EXPANDED && config != PLACEMENT_PREVIEW_FLUID_EXPANDED)
                .filter(config -> !PLACEMENT_PREVIEW_CHILDREN.contains(config) || PLACEMENT_PREVIEW_EXPANDED.getBooleanValue())
                .filter(config -> !PLACEMENT_PREVIEW_FLUID_CHILDREN.contains(config) || (PLACEMENT_PREVIEW_EXPANDED.getBooleanValue() && PLACEMENT_PREVIEW_FLUID_EXPANDED.getBooleanValue()))
                //#endif
                .filter(config -> config != RANGE_FEEDING_EXPANDED)
                .filter(config -> !RANGE_FEEDING_CHILDREN.contains(config) || RANGE_FEEDING_EXPANDED.getBooleanValue())
                .filter(config -> !AUTO_EAT_CHILDREN.contains(config) || AUTO_EAT_EXPANDED.getBooleanValue())
                .filter(config -> config != BOSS_BAR_MERGE_EXPANDED && config != BETTER_BOSS_BAR_EXPANDED)
                .filter(config -> config != INVISIBLE_BLOCKS_EXPANDED && config != REMOVE_COOLDOWN_EXPANDED)
                .filter(config -> !REMOVE_COOLDOWN_CHILDREN.contains(config) || REMOVE_COOLDOWN_EXPANDED.getBooleanValue())
                .filter(config -> !INVISIBLE_BLOCK_CHILDREN.contains(config) || INVISIBLE_BLOCKS_EXPANDED.getBooleanValue())
                .filter(config -> !BETTER_BOSS_BAR_CHILDREN.contains(config) || BETTER_BOSS_BAR_EXPANDED.getBooleanValue())
                .filter(config -> !BOSS_BAR_MERGE_CHILDREN.contains(config) || BETTER_BOSS_BAR_EXPANDED.getBooleanValue() && BOSS_BAR_MERGE_EXPANDED.getBooleanValue())
    //#endif
    //#if MC >= 1.21.1
                .filter(config -> config != ITEM_DESPAWN_EXPANDED)
                .filter(config -> !ITEM_DESPAWN_CHILDREN.contains(config) || ITEM_DESPAWN_EXPANDED.getBooleanValue())
    //#endif
    //#if MC >= 1.21.1
                .filter(config -> config != ENTITY_GLOW_RULES && config != BLOCK_GLOW_RULES &&
                        config != ENTITY_GLOW_EXPANDED && config != BLOCK_GLOW_EXPANDED)
                .filter(config -> !ENTITY_GLOW_CHILDREN.contains(config) || ENTITY_GLOW_EXPANDED.getBooleanValue())
                .filter(config -> !BLOCK_GLOW_CHILDREN.contains(config) || BLOCK_GLOW_EXPANDED.getBooleanValue())
    //#endif
                .filter(config -> config != IME_SETTINGS_EXPANDED &&
                        config != KEYBIND_WHEEL_EXPANDED &&
                        config != CONFIG_GROUPING_EXPANDED &&
                        config != KEYMAP_SETTINGS_EXPANDED &&
                        config != NIGHT_VISION_FADE_EXPANDED &&
                        config != VOID_TRADING_EXPANDED &&
                        config != FAST_SCROLLING_EXPANDED &&
                        config != CJK_LATIN_SPACING_EXPANDED &&
                        config != BRIDGING_EXPANDED &&
                        config != MAP_IN_SLOT_EXPANDED &&
                        config != DRAGGABLE_LISTS_EXPANDED &&
                        config != GIVE_FULL_INVENTORY_EXPANDED &&
                        config != WAYPOINT_SHARING_EXPANDED &&
                        config != CONDENSED_CREATIVE_EXPANDED &&
                        //#if MC >= 1.21.1
                        config != CREATIVE_SCROLL_SPEED_EXPANDED &&
                        //#endif
                        config != ITEM_SEARCH_HISTORY_EXPANDED &&
                        config != ITEM_MANAGER_RECIPE_HISTORY_EXPANDED &&
                        config != PlantCenteringConfigs.CENTER_PLANT_MODELS_EXPANDED)
                .filter(config -> config != CONFLUX_MAP_EXTENSIONS_EXPANDED && config != LITEMATICA_REFILL_EXPANDED && config != PRINTER_REFILL_EXPANDED)
                //#if MC == 26.3
                .filter(config -> config != VOXY_EXPANDED && (!VOXY_CHILDREN.contains(config) || VOXY_EXPANDED.getBooleanValue()))
                //#endif

    //#if MC >= 1.21.1
                .filter(config -> config != KEEP_CONFIG_POSITION_EXPANDED)
                .filter(config -> !KEEP_CONFIG_POSITION_CHILDREN.contains(config) || KEEP_CONFIG_POSITION_EXPANDED.getBooleanValue())
    //#endif
                .filter(config -> !KEYBIND_PIE_SETTINGS.contains(config) || KEYBIND_WHEEL_EXPANDED.getBooleanValue())
                .filter(config -> !CONFIG_GROUPING_CHILDREN.contains(config) || CONFIG_GROUPING_EXPANDED.getBooleanValue())
                //#if MC >= 1.21.1
                .filter(config -> config != MASA_FAVORITES_EXPANDED)
                .filter(config -> config != MASA_BETTER_SWITCHER_EXPANDED)
                .filter(config -> !MASA_FAVORITES_CHILDREN.contains(config) || MASA_FAVORITES_EXPANDED.getBooleanValue())
                .filter(config -> !MASA_SWITCHER_CHILDREN.contains(config) || MASA_FAVORITES_EXPANDED.getBooleanValue() && MASA_BETTER_SWITCHER_EXPANDED.getBooleanValue())
                //#endif
                .filter(config -> !KEYMAP_SETTINGS_CHILDREN.contains(config) || KEYMAP_SETTINGS_EXPANDED.getBooleanValue())
                .filter(config -> config != NIGHT_VISION_FADE_SECONDS || NIGHT_VISION_FADE_EXPANDED.getBooleanValue())
                .filter(config -> !isVoidTradingChild(config) || VOID_TRADING_EXPANDED.getBooleanValue())
                .filter(config -> !isConfluxMapExtensionChild(config) || CONFLUX_MAP_EXTENSIONS_EXPANDED.getBooleanValue())
    //#if MC >= 1.21.1
                .filter(config -> config != LITEMATICA_SAVE_FILTER_EXPANDED && config != LITEMATICA_DELETE_FILTER_EXPANDED)
                .filter(config -> !LITEMATICA_SAVE_FILTER_CHILDREN.contains(config) || LITEMATICA_SAVE_FILTER_EXPANDED.getBooleanValue())
                .filter(config -> !LITEMATICA_DELETE_FILTER_CHILDREN.contains(config) || LITEMATICA_DELETE_FILTER_EXPANDED.getBooleanValue())
                .filter(config -> config != LITEMATICA_PASTE_FILTER_EXPANDED)
                .filter(config -> !LITEMATICA_PASTE_FILTER_CHILDREN.contains(config) || LITEMATICA_PASTE_FILTER_EXPANDED.getBooleanValue())
    //#endif
                .filter(config -> !LITEMATICA_REFILL_CHILDREN.contains(config) || LITEMATICA_REFILL_EXPANDED.getBooleanValue())
                .filter(config -> !PRINTER_REFILL_CHILDREN.contains(config) || PRINTER_REFILL_EXPANDED.getBooleanValue())

                .filter(config -> !FAST_SCROLLING_CHILDREN.contains(config) || FAST_SCROLLING_EXPANDED.getBooleanValue())
                .filter(config -> !CJK_LATIN_SPACING_CHILDREN.contains(config) || CJK_LATIN_SPACING_EXPANDED.getBooleanValue())
                .filter(config -> !BRIDGING_CHILDREN.contains(config) || BRIDGING_EXPANDED.getBooleanValue())
                .filter(config -> !IME_CHILDREN.contains(config) || IME_SETTINGS_EXPANDED.getBooleanValue())
                .filter(config -> !isMapServerChild(config) || MAP_IN_SLOT_EXPANDED.getBooleanValue())
                .filter(config -> (config != GIVE_FULL_INVENTORY && config != BUNDLE_FILL && config != FILL_SAFETY) || GIVE_FULL_INVENTORY_EXPANDED.getBooleanValue())
                .filter(config -> !isWaypointSharingChild(config) || WAYPOINT_SHARING_EXPANDED.getBooleanValue())
                .filter(config -> !isDraggableChild(config) || DRAGGABLE_LISTS_EXPANDED.getBooleanValue())
                //#if MC >= 1.21.1
                //#if MC >= 1.21.1
                .filter(config -> config != FLUID_TRANSPARENCY_EXPANDED)
                .filter(config -> config != BLOCK_RENDER_DISABLE_EXPANDED)
                .filter(config -> !BLOCK_RENDER_GROUP_CHILDREN.contains(config) || BLOCK_RENDER_DISABLE_EXPANDED.getBooleanValue())
                .filter(config -> !FLUID_TRANSPARENCY_CHILDREN.contains(config) || FLUID_TRANSPARENCY_EXPANDED.getBooleanValue())
                //#endif
                .filter(config -> config != ENTITY_RENDER_DISABLE_EXPANDED)
    //#if MC >= 1.21.1
                .filter(config -> config != RENDER_FILTER_DATA)
    //#endif
                .filter(config -> !ENTITY_RENDER_DISABLE_CHILDREN.contains(config) || ENTITY_RENDER_DISABLE_EXPANDED.getBooleanValue())
                //#endif
                .filter(config -> config != ENTITY_RENDER_AGGREGATION_EXPANDED)
                .filter(config -> !isEntityAggregationChild(config) || ENTITY_RENDER_AGGREGATION_EXPANDED.getBooleanValue())
                //#if MC >= 1.21.1
                .filter(config -> config != ITEM_RENDER_AGGREGATION_EXPANDED)
                .filter(config -> !isItemAggregationChild(config) || ITEM_RENDER_AGGREGATION_EXPANDED.getBooleanValue())
                //#endif
                .filter(config -> !CONDENSED_CREATIVE_CHILDREN.contains(config) || CONDENSED_CREATIVE_EXPANDED.getBooleanValue())
                //#if MC >= 1.21.1
                .filter(config -> !CREATIVE_SCROLL_SPEED_CHILDREN.contains(config) || CREATIVE_SCROLL_SPEED_EXPANDED.getBooleanValue())
                //#endif
                .filter(config -> !ITEM_SEARCH_HISTORY_CHILDREN.contains(config) || ITEM_SEARCH_HISTORY_EXPANDED.getBooleanValue())
                .filter(config -> !ITEM_MANAGER_RECIPE_HISTORY_CHILDREN.contains(config) || ITEM_MANAGER_RECIPE_HISTORY_EXPANDED.getBooleanValue())
                .filter(config -> !PLANT_CENTERING_CHILDREN.contains(config) || PlantCenteringConfigs.CENTER_PLANT_MODELS_EXPANDED.getBooleanValue())
                .toList();
    }

    private static boolean isDraggableChild(IConfigBase config)
    {
        return config == DRAG_RESOURCE_MODE || config == DRAG_SERVER_MODE ||
                config == DRAG_HIDE_RESOURCE_ARROWS || config == DRAG_HIDE_SERVER_ARROWS;
    }

    private static boolean isEntityAggregationChild(IConfigBase config)
    {
        return config == ENTITY_AGGREGATION_COUNT_ONLY ||
                //#if MC >= 1.21.1
                config == ENTITY_AGGREGATION_COUNT_DISPLAY || config == ENTITY_AGGREGATION_COUNT_DISPLAY_HOTKEY ||
                //#endif
//#if MC >= 1.21.1
                config == ENTITY_AGGREGATION_SEPARATE_SIZES ||
//#endif
                config == ENTITY_AGGREGATION_RADIUS || config == ENTITY_AGGREGATION_THRESHOLD ||
                config == ENTITY_AGGREGATION_SCAN_INTERVAL ||
                config == ENTITY_AGGREGATION_LABEL_POSITION || config == ENTITY_AGGREGATION_LIST_MODE ||
                config == ENTITY_AGGREGATION_WHITELIST || config == ENTITY_AGGREGATION_BLACKLIST;
    }

    //#if MC >= 1.21.1
    private static boolean isItemAggregationChild(IConfigBase config)
    {
        return config == ITEM_AGGREGATION_THRESHOLD || config == ITEM_AGGREGATION_RADIUS ||
                config == ITEM_AGGREGATION_MERGE_DAMAGE ||
                config == ITEM_AGGREGATION_MERGE_ENCHANTMENTS ||
                config == ITEM_AGGREGATION_MERGE_MIXED_ENCHANTMENTS ||
                //#if MC >= 1.21.1
                config == ITEM_AGGREGATION_COUNT_DISPLAY || config == ITEM_AGGREGATION_COUNT_DISPLAY_HOTKEY ||
                config == ITEM_AGGREGATION_NAME_DISPLAY ||
                //#endif
                config == ITEM_AGGREGATION_LIST_MODE || config == ITEM_AGGREGATION_WHITELIST ||
                config == ITEM_AGGREGATION_BLACKLIST || config == ITEM_AGGREGATION_LABEL_POSITION ||
                config == ITEM_AGGREGATION_SCAN_INTERVAL;
    }
    //#endif

    private static boolean isVoidTradingChild(IConfigBase config)
    {
        return config == VOID_TRADING_FAKE_PLAYER_NAMES ||
                config == VOID_TRADING_AUTO_DETECT_FAKE_PLAYERS ||
                config == VOID_TRADING_RECOVERY_MODE ||
                config == VOID_TRADING_AUTO_TRADE ||
                config == VOID_TRADING_AUTO_OPEN ||
                config == VOID_TRADING_AUTO_OPEN_CANCEL ||
                config == VOID_TRADING_TRADE_INDICES ||
                config == VOID_TRADING_TRADE_SPECIFIED_ITEMS ||
                config == VOID_TRADING_TRADE_ITEMS ||
                config == VOID_TRADING_AUTO_CLOSE ||
                config == VOID_TRADING_DROP_TRADE_ITEMS ||
                config == VOID_TRADING_AUTO_UNCRAFT_EMERALD_BLOCKS ||
                config == VOID_TRADING_QUICK_SHULKER;
    }

    private static boolean isConfluxMapExtensionChild(IConfigBase config)
    {
        return
                //#if MC >= 1.21.1
                config == CONFLUX_MAP_QUICK_PUBLISH || config == CONFLUX_MAP_REMEMBER_LIST ||
                //#endif
                config == CONFLUX_MAP_ALL_DIMENSIONS || config == CONFLUX_MAP_PUBLIC_WAYPOINTS ||
                config == CONFLUX_MAP_SHOW_BOTH_WAYPOINTS ||
                //#if MC >= 1.21.1
                config == CONFLUX_MAP_WAYPOINT_ORDER || config == CONFLUX_MAP_WAYPOINT_COMPACT ||
                config == CONFLUX_MAP_WAYPOINT_DIMENSION || config == CONFLUX_MAP_WAYPOINT_DISTANCE ||
                //#else
                //$$ config == CONFLUX_MAP_WAYPOINT_LIST_LAYOUT ||
                //#endif
                config == CONFLUX_MAP_CLOSE_AFTER_TELEPORT || config == CONFLUX_MAP_UNKNOWN_HEIGHT ||
                config == CONFLUX_MAP_TEMPORARY_WAYPOINT;
    }


    private static List<IConfigBase> groupedPortedView()
    {
        if (CUSTOM_CONFIG_GROUPS.getBooleanValue())
        {
            return visibleConfigs(PORTED);
        }
        java.util.ArrayList<IConfigBase> result = new java.util.ArrayList<>();
        for (IConfigBase config : PORTED)
        {
            //#if MC >= 1.21.1
            if (isWorldSaveManagementChild(config) && !CUSTOM_SAVES_PATHS_EXPANDED.getBooleanValue()) continue;
            //#endif
            //#if MC >= 1.21.1
            if (config == MASA_FAVORITES_EXPANDED || config == MASA_BETTER_SWITCHER_EXPANDED) continue;
            if (config == MASA_FAVORITES)
            {
                result.add(config);
                if (MASA_FAVORITES_EXPANDED.getBooleanValue())
                {
                    result.addAll(MASA_FAVORITES_CHILDREN);
                    if (MASA_BETTER_SWITCHER_EXPANDED.getBooleanValue()) result.addAll(MASA_SWITCHER_CHILDREN);
                }
                continue;
            }
            if (MASA_FAVORITES_CHILDREN.contains(config)) continue;
            if (MASA_SWITCHER_CHILDREN.contains(config)) continue;
            //#endif
    //#if MC >= 1.21.1
            if (config == KEEP_CONFIG_POSITION_EXPANDED) continue;
    //#endif
            if (config == CONFLUX_MAP_EXTENSIONS_EXPANDED)
            {
                continue;
            }

            if (config == MAP_IN_SLOT_EXPANDED || config == DRAGGABLE_LISTS_EXPANDED ||
                    config == NIGHT_VISION_FADE_EXPANDED ||
                    config == VOID_TRADING_EXPANDED ||
                    config == FAST_SCROLLING_EXPANDED ||
                    config == CJK_LATIN_SPACING_EXPANDED ||
                    config == BRIDGING_EXPANDED ||
                    config == KEYBIND_WHEEL_EXPANDED || config == IME_SETTINGS_EXPANDED ||
                    config == CONFIG_GROUPING_EXPANDED ||
                    config == KEYMAP_SETTINGS_EXPANDED ||
                    config == GIVE_FULL_INVENTORY_EXPANDED || config == CUSTOM_SAVES_PATHS_EXPANDED ||
                    config == CONDENSED_CREATIVE_EXPANDED || config == ITEM_SEARCH_HISTORY_EXPANDED ||
                    config == PlantCenteringConfigs.CENTER_PLANT_MODELS_EXPANDED)
            {
                continue;
            }
            if (config == ITEM_SEARCH_HISTORY)
            {
                result.add(config);
                if (ITEM_SEARCH_HISTORY_EXPANDED.getBooleanValue()) result.addAll(ITEM_SEARCH_HISTORY_CHILDREN);
                continue;
            }
            if (ITEM_SEARCH_HISTORY_CHILDREN.contains(config))
            {
                continue;
            }
            if (config == CONFIG_GROUPING_GROUP)
            {
                result.add(config);
                if (CONFIG_GROUPING_EXPANDED.getBooleanValue()) result.addAll(CONFIG_GROUPING_CHILDREN);
                continue;
            }
            if (CONFIG_GROUPING_CHILDREN.contains(config))
            {
                continue;
            }
            if (config == KEYMAP_SETTINGS_GROUP)
            {
                result.add(config);
                if (KEYMAP_SETTINGS_EXPANDED.getBooleanValue()) result.addAll(KEYMAP_SETTINGS_CHILDREN);
                continue;
            }
            if (KEYMAP_SETTINGS_CHILDREN.contains(config))
            {
                continue;
            }
            if (isMapServerChild(config))
            {
                if (MAP_IN_SLOT_EXPANDED.getBooleanValue()) result.add(config);
            }
            else if (isDraggableChild(config))
            {
                if (DRAGGABLE_LISTS_EXPANDED.getBooleanValue()) result.add(config);
            }
            else if (!isExpandedChild(config) || isGenericExpandedChildVisible(config))
            {
                result.add(config);
            }
        }
        return result;
    }

    private static boolean isMapServerChild(IConfigBase config)
    {
        return config == MAP_IN_HOTBAR || config == MAP_IN_INVENTORY ||
                config == SERVER_ICON_CACHE || config == SERVER_ICON_MATCH_MODE ||
                config == SERVER_ICON_CACHE_LIMIT || config == CLEAR_SERVER_ICON_CACHE;
    }

    private static boolean isWaypointSharingChild(IConfigBase config)
    {
        return config == IMPORT_WAYPOINT_BUNDLE || config == EXPORT_ALL_DIMENSIONS ||
                config == EXPORT_CURRENT_DIMENSION || config == EXPORT_CURRENT_SET ||
                config == DEDUPE_WAYPOINTS || config == WAYPOINT_HISTORY;
    }

    private static List<IConfigBase> groupedView(
            List<IConfigBase> configs,
            ConfigGroupHeader header,
            java.util.function.Predicate<IConfigBase> childPredicate)
    {
        if (CUSTOM_CONFIG_GROUPS.getBooleanValue())
        {
            return visibleConfigs(configs);
        }
        java.util.ArrayList<IConfigBase> result = new java.util.ArrayList<>();
        boolean inserted = false;
        for (IConfigBase config : configs)
        {
            if (config == IME_SETTINGS_EXPANDED || config == KEYBIND_WHEEL_EXPANDED ||
                    config == MAP_IN_SLOT_EXPANDED || config == WAYPOINT_SHARING_EXPANDED ||
                    config == GIVE_FULL_INVENTORY_EXPANDED)
            {
                continue;
            }
            if (childPredicate.test(config))
            {
                if (!inserted)
                {
                    result.add(header);
                    inserted = true;
                }
                if (header.getExpansion().getBooleanValue())
                {
                    result.add(config);
                }
            }
            else if (!isExpandedChild(config) || isGenericExpandedChildVisible(config))
            {
                result.add(config);
            }
        }
        return result;
    }

    private static boolean isGenericExpandedChildVisible(IConfigBase config)
    {
        //#if MC == 26.3
        if (VOXY_CHILDREN.contains(config)) return VOXY_EXPANDED.getBooleanValue();
        //#endif
        //#if MC >= 1.21.1
        if (FREE_CROSSHAIR_CHILDREN.contains(config)) return FREE_CROSSHAIR_EXPANDED.getBooleanValue();
        if (LOGGER_CHILDREN.contains(config)) return LOGGER_EXPANDED.getBooleanValue();
        //#endif
        //#if MC >= 1.21.1
        if (config == REGISTRY_PICKER_ENTITY_MODELS) return REGISTRY_PICKER_EXPANDED.getBooleanValue();
        if (config == REGISTRY_PICKER_ENTRY_TOGGLE || config == REGISTRY_PICKER_GROUPS) return REGISTRY_PICKER_EXPANDED.getBooleanValue();
        if (ALL_MODE_HUD_CHILDREN.contains(config)) return ALL_MODE_HUD_EXPANDED.getBooleanValue();
        if (CONTAINER_COMPARATOR_CHILDREN.contains(config)) return CONTAINER_COMPARATOR_EXPANDED.getBooleanValue();
    //#if MC >= 1.21.1
        if (GUI_OPACITY_CHILDREN.contains(config)) return GUI_OPACITY_EXPANDED.getBooleanValue();
        if (ADVANCEMENTS_CHILDREN.contains(config)) return ADVANCEMENTS_EXPANDED.getBooleanValue();
    //#endif
    //#if MC >= 1.21.1
        if (TREASURE_MAP_CHILDREN.contains(config)) return TREASURE_MAP_EXPANDED.getBooleanValue();
    //#endif

        //#endif
        //#if MC >= 1.21.1
        if (FLUID_TRANSPARENCY_CHILDREN.contains(config)) return FLUID_TRANSPARENCY_EXPANDED.getBooleanValue();
        if (BLOCK_RENDER_GROUP_CHILDREN.contains(config)) return BLOCK_RENDER_DISABLE_EXPANDED.getBooleanValue();
        //#endif
        //#if MC >= 1.21.1
        if (ENTITY_RENDER_DISABLE_CHILDREN.contains(config)) return ENTITY_RENDER_DISABLE_EXPANDED.getBooleanValue();
        //#endif
    //#if MC >= 1.21.1
        //#if MC >= 1.21.1
        if (AUTO_KELP_CHILDREN.contains(config)) return AUTO_KELP_EXPANDED.getBooleanValue();
        //#endif
        if (AUTO_EAT_CHILDREN.contains(config)) return AUTO_EAT_EXPANDED.getBooleanValue();
        //#if MC >= 1.21.1
        if (PLACEMENT_PREVIEW_FLUID_CHILDREN.contains(config)) return PLACEMENT_PREVIEW_EXPANDED.getBooleanValue() && PLACEMENT_PREVIEW_FLUID_EXPANDED.getBooleanValue();
        if (PLACEMENT_PREVIEW_CHILDREN.contains(config)) return PLACEMENT_PREVIEW_EXPANDED.getBooleanValue();
        //#endif
        if (RANGE_FEEDING_CHILDREN.contains(config)) return RANGE_FEEDING_EXPANDED.getBooleanValue();
        if (BETTER_BOSS_BAR_CHILDREN.contains(config)) return BETTER_BOSS_BAR_EXPANDED.getBooleanValue();
        if (BOSS_BAR_MERGE_CHILDREN.contains(config)) return BETTER_BOSS_BAR_EXPANDED.getBooleanValue() && BOSS_BAR_MERGE_EXPANDED.getBooleanValue();
        if (INVISIBLE_BLOCK_CHILDREN.contains(config)) return INVISIBLE_BLOCKS_EXPANDED.getBooleanValue();
        if (REMOVE_COOLDOWN_CHILDREN.contains(config)) return REMOVE_COOLDOWN_EXPANDED.getBooleanValue();
    //#endif
    //#if MC >= 1.21.1
        if (ITEM_DESPAWN_CHILDREN.contains(config)) return ITEM_DESPAWN_EXPANDED.getBooleanValue();
    //#endif
        if (isEntityAggregationChild(config)) return ENTITY_RENDER_AGGREGATION_EXPANDED.getBooleanValue();
        //#if MC >= 1.21.1
        if (isItemAggregationChild(config)) return ITEM_RENDER_AGGREGATION_EXPANDED.getBooleanValue();
        //#endif
    //#if MC >= 1.21.1
        if (KEEP_CONFIG_POSITION_CHILDREN.contains(config)) return KEEP_CONFIG_POSITION_EXPANDED.getBooleanValue();
    //#endif
        if (config == NIGHT_VISION_FADE_SECONDS)
        {
            return NIGHT_VISION_FADE_EXPANDED.getBooleanValue();
        }
        if (isVoidTradingChild(config))
        {
            return VOID_TRADING_EXPANDED.getBooleanValue();
        }
    //#if MC >= 1.21.1
        if (LITEMATICA_SAVE_FILTER_CHILDREN.contains(config)) return LITEMATICA_SAVE_FILTER_EXPANDED.getBooleanValue();
        if (LITEMATICA_DELETE_FILTER_CHILDREN.contains(config)) return LITEMATICA_DELETE_FILTER_EXPANDED.getBooleanValue();
        if (LITEMATICA_PASTE_FILTER_CHILDREN.contains(config)) return LITEMATICA_PASTE_FILTER_EXPANDED.getBooleanValue();
    //#endif
        if (LITEMATICA_REFILL_CHILDREN.contains(config)) return LITEMATICA_REFILL_EXPANDED.getBooleanValue();
        if (PRINTER_REFILL_CHILDREN.contains(config)) return PRINTER_REFILL_EXPANDED.getBooleanValue();
        if (isConfluxMapExtensionChild(config))
        {
            return CONFLUX_MAP_EXTENSIONS_EXPANDED.getBooleanValue();
        }

        if (FAST_SCROLLING_CHILDREN.contains(config))
        {
            return FAST_SCROLLING_EXPANDED.getBooleanValue();
        }
        if (CJK_LATIN_SPACING_CHILDREN.contains(config))
        {
            return CJK_LATIN_SPACING_EXPANDED.getBooleanValue();
        }
        if (BRIDGING_CHILDREN.contains(config))
        {
            return BRIDGING_EXPANDED.getBooleanValue();
        }
        if (KEYBIND_PIE_SETTINGS.contains(config))
        {
            return KEYBIND_WHEEL_EXPANDED.getBooleanValue();
        }
        if (CONFIG_GROUPING_CHILDREN.contains(config))
        {
            return CONFIG_GROUPING_EXPANDED.getBooleanValue();
        }
        //#if MC >= 1.21.1
        if (MASA_FAVORITES_CHILDREN.contains(config)) return MASA_FAVORITES_EXPANDED.getBooleanValue();
        if (MASA_SWITCHER_CHILDREN.contains(config)) return MASA_FAVORITES_EXPANDED.getBooleanValue() && MASA_BETTER_SWITCHER_EXPANDED.getBooleanValue();
        //#endif
        if (KEYMAP_SETTINGS_CHILDREN.contains(config))
        {
            return KEYMAP_SETTINGS_EXPANDED.getBooleanValue();
        }
        if (IME_CHILDREN.contains(config))
        {
            return IME_SETTINGS_EXPANDED.getBooleanValue();
        }
        if (config == GIVE_FULL_INVENTORY || config == BUNDLE_FILL || config == FILL_SAFETY)
        {
            return GIVE_FULL_INVENTORY_EXPANDED.getBooleanValue();
        }
        if (CONDENSED_CREATIVE_CHILDREN.contains(config))
        {
            return CONDENSED_CREATIVE_EXPANDED.getBooleanValue();
        }
    //#if MC >= 1.21.1
        if (CREATIVE_SCROLL_SPEED_CHILDREN.contains(config))
        {
            return CREATIVE_SCROLL_SPEED_EXPANDED.getBooleanValue();
        }
    //#endif
        if (ITEM_SEARCH_HISTORY_CHILDREN.contains(config))
        {
            return ITEM_SEARCH_HISTORY_EXPANDED.getBooleanValue();
        }
        if (ITEM_MANAGER_RECIPE_HISTORY_CHILDREN.contains(config))
        {
            return ITEM_MANAGER_RECIPE_HISTORY_EXPANDED.getBooleanValue();
        }
        if (PLANT_CENTERING_CHILDREN.contains(config))
        {
            return PlantCenteringConfigs.CENTER_PLANT_MODELS_EXPANDED.getBooleanValue();
        }
        return true;
    }

    private static void migrateLegacyConfig()
    {
        Path oldFile = getConfigDirectory().resolve(CONFIG_FILE_NAME);
        Path directory = getHalfMasaDirectory();
        Path newFile = directory.resolve(CONFIG_FILE_NAME);
        if (!Files.isReadable(oldFile))
        {
            return;
        }

        try
        {
            Files.createDirectories(directory);
            if (!Files.exists(newFile))
            {
                Files.copy(oldFile, newFile, StandardCopyOption.COPY_ATTRIBUTES);
            }

            Path legacy = directory.resolve("legacy");
            Files.createDirectories(legacy);
            String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(LocalDateTime.now());
            Files.move(oldFile, legacy.resolve("halfmasa-" + timestamp + ".json.bak"));
        }
        catch (Exception exception)
        {
            XaeroWorldBinding.LOGGER.warn("Failed to migrate the legacy halfmasa config", exception);
        }
    }

    private static JsonElement parseJsonFile(Path file)
    {
        //#if MC > 1.21.10
        return JsonUtils.parseJsonFile(file);
        //#else
        //$$ return JsonUtils.parseJsonFileAsPath(file);
        //#endif
    }

    private static boolean writeJsonToFile(JsonObject root, Path file)
    {
        //#if MC > 1.21.10
        return JsonUtils.writeJsonToFile(root, file);
        //#else
        //$$ return JsonUtils.writeJsonToFileAsPath(root, file);
        //#endif
    }

    private static void disableNewFeaturesByDefault()
    {
        ENABLE_GIVE_FULL_INVENTORY.setBooleanValue(false);
        SCREENSHOT_TO_CLIPBOARD.setBooleanValue(false);
        SKIP_RESOURCE_PACK_COMPATIBILITY_CHECK.setBooleanValue(false);
        ELYTRA_TIME_TOOLTIP.setBooleanValue(false);
        REPORT_ELYTRA_TIME.setValueFromString("");
        DISABLE_PAUSED_ITEM_TRAJECTORY_PREDICTION.setBooleanValue(false);
        BOAT_VIEW_360.setBooleanValue(false);
        BOAT_ITEM_VIEW.setBooleanValue(false);
        INVENTORY_MOVE.setBooleanValue(false);
        DISABLE_FLUID_RENDERING.setBooleanValue(false);
        DISABLE_NON_SOURCE_FLUID_RENDERING.setBooleanValue(false);
        ENTITY_RENDER_AGGREGATION.setBooleanValue(false);
        FAST_WORLD_LOADING_SCREEN.setBooleanValue(false);
        FAST_RESOURCE_PACK_LOADING_SCREEN.setBooleanValue(false);
        BETTER_SAVED_HOTBARS.setBooleanValue(false);
        COOLDOWN_AUTO_ATTACK.setBooleanValue(false);
        DRAGGABLE_LISTS.setBooleanValue(false);
        BRIDGING_ASSIST.setBooleanValue(false);
        KEYBIND_PIE_MENU.setBooleanValue(false);
        TWEAKEROO_COLLAPSIBLE_CONFIG.setBooleanValue(false);
        CUSTOM_CONFIG_GROUPS.setBooleanValue(false);
        KEYMAP_DIRECT_REBIND.setBooleanValue(false);
        KEYMAP_RELEASE_CONFIRM.setBooleanValue(false);
        CLICK_AND_SEND.setBooleanValue(false);
        CJK_LATIN_SPACING.setBooleanValue(false);
        MAP_IN_SLOT.setBooleanValue(false);
        SERVER_ICON_CACHE.setBooleanValue(true);
        TOAST_KILLER.setBooleanValue(false);
        SERVER_PINGER_FIX.setBooleanValue(false);
        CONTINGAME_IME.setBooleanValue(false);
        CONDENSED_CREATIVE.setBooleanValue(false);
        KEEP_MOD_MENU_SCROLL.setBooleanValue(false);
        ITEM_SEARCH_HISTORY.setBooleanValue(false);
        ITEM_MANAGER_RECIPE_HISTORY.setBooleanValue(false);
    }
}
