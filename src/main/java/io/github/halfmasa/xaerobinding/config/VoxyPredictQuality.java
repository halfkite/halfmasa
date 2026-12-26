package io.github.halfmasa.xaerobinding.config;

//#if MC == 26.3
import fi.dy.masa.malilib.config.IConfigOptionListEntry;
import fi.dy.masa.malilib.util.StringUtils;

import java.util.Locale;

public enum VoxyPredictQuality implements IConfigOptionListEntry
{
    FASTEST(8), BALANCED(4), FINE(2);

    private final int step;

    VoxyPredictQuality(int step) { this.step = step; }

    public int step() { return this.step; }
    public String translationKey() { return "halfmasa.config.extensions.label.voxyPredictQuality." + getStringValue(); }
    @Override public String getStringValue() { return name().toLowerCase(Locale.ROOT); }
    @Override public String getDisplayName() { return StringUtils.translate(translationKey()); }

    @Override
    public VoxyPredictQuality cycle(boolean forward)
    {
        return values()[Math.floorMod(ordinal() + (forward ? 1 : -1), values().length)];
    }

    @Override
    public VoxyPredictQuality fromString(String value)
    {
        for (var quality : values()) if (quality.name().equalsIgnoreCase(value)) return quality;
        return BALANCED;
    }

    public static VoxyPredictQuality fromStep(int step)
    {
        for (var quality : values()) if (quality.step == step) return quality;
        throw new IllegalArgumentException("Invalid Voxy prediction step " + step);
    }
}
//#endif
