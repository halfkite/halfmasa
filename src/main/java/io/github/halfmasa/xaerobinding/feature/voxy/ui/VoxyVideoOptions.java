package io.github.halfmasa.xaerobinding.feature.voxy.ui;

//#if MC == 26.3
import fi.dy.masa.malilib.config.options.ConfigBooleanHotkeyed;
import fi.dy.masa.malilib.config.options.ConfigInteger;
import io.github.halfmasa.xaerobinding.XaeroWorldBinding;
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.config.VoxyPredictQuality;
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyCacheActions;
import net.caffeinemc.mods.sodium.api.config.StorageEventHandler;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionGroupBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class VoxyVideoOptions
{
    static final Identifier NUMERIC_INPUT = id("voxy_numeric_input");
    static final Identifier CAVE_DEPTH = id("voxy_cave_depth");
    static final Identifier PREDICT_THREADS = id("voxy_predict_threads");
    static final Identifier PREDICT_INTERVAL = id("voxy_predict_interval");
    private static final Identifier PREDICTION = id("voxy_prediction");
    static final Identifier PREDICT_DENSITY = id("voxy_predict_density");
    private static final Identifier PREDICT_TREES = id("voxy_predict_trees");
    private static final Identifier PREDICT_PROGRESS = id("voxy_predict_progress");
    private static final Identifier COMPACT = id("voxy_compact_storage");
    private static final Identifier SURFACE = id("voxy_surface_only");
    private static final StorageEventHandler SAVE = () -> new Configs().save();

    private VoxyVideoOptions() {}

    public static OptionGroupBuilder group(ConfigBuilder builder)
    {
        return builder.createOptionGroup().setName(Component.literal("HalfMasa"))
                .addOption(toggle(builder, id("voxy_external_storage"), Configs.VOXY_EXTERNAL_STORAGE))
                .addOption(toggle(builder, COMPACT, Configs.VOXY_COMPACT_STORAGE))
                .addOption(toggle(builder, SURFACE, Configs.VOXY_SURFACE_ONLY)
                        .setEnabledProvider(state -> state.readBooleanOption(COMPACT), COMPACT))
                .addOption(surfaceOption(toggle(builder, id("voxy_protect_perimeters"), Configs.VOXY_PROTECT_PERIMETERS)))
                .addOption(surfaceOption(number(builder, CAVE_DEPTH, Configs.VOXY_CAVE_DEPTH)))
                .addOption(surfaceOption(toggle(builder, id("voxy_protect_builds"), Configs.VOXY_PROTECT_BUILDS)))
                .addOption(toggle(builder, PREDICTION, Configs.VOXY_PREDICTION))
                .addOption(predictionOption(toggle(builder, id("voxy_predict_bar"), Configs.VOXY_PREDICT_BAR)))
                .addOption(predictionOption(quality(builder)))
                .addOption(predictionOption(toggle(builder, PREDICT_TREES, Configs.VOXY_PREDICT_TREES)))
                .addOption(number(builder, PREDICT_DENSITY, Configs.VOXY_PREDICT_DENSITY)
                        .setEnabledProvider(state -> state.readBooleanOption(PREDICTION) && state.readBooleanOption(PREDICT_TREES),
                                PREDICTION, PREDICT_TREES))
                .addOption(predictionOption(number(builder, PREDICT_THREADS, Configs.VOXY_PREDICT_THREADS)))
                .addOption(predictionOption(toggle(builder, PREDICT_PROGRESS, Configs.VOXY_PREDICT_PROGRESS)))
                .addOption(number(builder, PREDICT_INTERVAL, Configs.VOXY_PREDICT_INTERVAL)
                        .setEnabledProvider(state -> state.readBooleanOption(PREDICTION) && state.readBooleanOption(PREDICT_PROGRESS),
                                PREDICTION, PREDICT_PROGRESS))
                .addOption(predictionOption(toggle(builder, id("voxy_predict_throttle"), Configs.VOXY_PREDICT_THROTTLE)))
                .addOption(toggle(builder, NUMERIC_INPUT, Configs.VOXY_NUMERIC_INPUT))
                .addOption(action(builder, id("voxy_move_cache"), "voxyMoveCache", false))
                .addOption(action(builder, id("voxy_delete_cache"), "voxyDeleteCache", true));
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath(XaeroWorldBinding.MOD_ID, path);
    }

    private static OptionBuilder surfaceOption(OptionBuilder option)
    {
        return option.setEnabledProvider(state -> state.readBooleanOption(COMPACT) && state.readBooleanOption(SURFACE),
                COMPACT, SURFACE);
    }

    private static OptionBuilder predictionOption(OptionBuilder option)
    {
        return option.setEnabledProvider(state -> state.readBooleanOption(PREDICTION), PREDICTION);
    }

    private static OptionBuilder quality(ConfigBuilder builder)
    {
        var config = Configs.VOXY_PREDICT_QUALITY;
        return builder.createEnumOption(id("voxy_predict_quality"), VoxyPredictQuality.class)
                .setName(Component.translatable("halfmasa.config.extensions.name." + config.getName()))
                .setTooltip(Component.translatable("halfmasa.config.extensions.comment." + config.getName()))
                .setDefaultValue((VoxyPredictQuality) config.getDefaultOptionListValue())
                .setElementNameProvider(value -> Component.translatable(value.translationKey()))
                .setBinding(config::setOptionListValue, () -> (VoxyPredictQuality) config.getOptionListValue())
                .setStorageHandler(SAVE);
    }

    private static OptionBuilder number(ConfigBuilder builder, Identifier id, ConfigInteger config)
    {
        return builder.createIntegerOption(id)
                .setName(Component.translatable("halfmasa.config.extensions.name." + config.getName()))
                .setTooltip(Component.translatable("halfmasa.config.extensions.comment." + config.getName()))
                .setDefaultValue(config.getDefaultIntegerValue())
                .setRange(config.getMinIntegerValue(), config.getMaxIntegerValue(), 1)
                .setValueFormatter(value -> Component.literal(Integer.toString(value)))
                .setBinding(config::setIntegerValue, config::getIntegerValue)
                .setStorageHandler(SAVE);
    }

    private static OptionBuilder toggle(ConfigBuilder builder, Identifier id, ConfigBooleanHotkeyed config)
    {
        return builder.createBooleanOption(id)
                .setName(Component.translatable("halfmasa.config.extensions.name." + config.getName()))
                .setTooltip(Component.translatable("halfmasa.config.extensions.comment." + config.getName()))
                .setDefaultValue(config.getDefaultBooleanValue())
                .setBinding(config::setBooleanValue, config::getBooleanValue)
                .setStorageHandler(SAVE);
    }

    private static OptionBuilder action(ConfigBuilder builder, Identifier id, String key, boolean delete)
    {
        return builder.createExternalButtonOption(id)
                .setName(Component.translatable("halfmasa.config.extensions.name." + key))
                .setTooltip(Component.translatable("halfmasa.config.extensions.comment." + key))
                .setScreenConsumer(screen -> VoxyCacheActions.open(delete));
    }
}
//#endif
