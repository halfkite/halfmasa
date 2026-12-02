package io.github.halfmasa.xaerobinding.compat;

//#if MC >= 1.21.1
import fi.dy.masa.malilib.config.options.ConfigBoolean;
import io.github.halfmasa.xaerobinding.XaeroWorldBinding;

/** Limits the Tweakeroo exception to admission of one selected marker. */
public final class TweakerooMarkerParticles
{
    private static final ThreadLocal<ConfigBoolean> BYPASSED_OPTION = new ThreadLocal<>();
    private static ConfigBoolean disableParticles;

    private TweakerooMarkerParticles() {}

    public static boolean bypasses(ConfigBoolean option)
    {
        return option == disableParticles && BYPASSED_OPTION.get() == option;
    }

    public static void add(boolean allowMarker, Runnable addParticle)
    {
        ConfigBoolean previous = BYPASSED_OPTION.get();
        ConfigBoolean bypass = allowMarker ? TweakerooOption.DISABLE_PARTICLES : null;
        if (previous == bypass)
        {
            addParticle.run();
            return;
        }
        if (bypass == null) BYPASSED_OPTION.remove();
        else BYPASSED_OPTION.set(bypass);
        try
        {
            addParticle.run();
        }
        finally
        {
            if (previous == null) BYPASSED_OPTION.remove();
            else BYPASSED_OPTION.set(previous);
        }
    }

    private static final class TweakerooOption
    {
        private static final ConfigBoolean DISABLE_PARTICLES = findOption();

        private static ConfigBoolean findOption()
        {
            try
            {
                disableParticles = (ConfigBoolean) Class.forName("fi.dy.masa.tweakeroo.config.Configs$Disable")
                        .getField("DISABLE_PARTICLES").get(null);
                return disableParticles;
            }
            catch (ReflectiveOperationException | LinkageError | ClassCastException error)
            {
                XaeroWorldBinding.LOGGER.warn("Unable to find Tweakeroo's disableParticles option", error);
                return null;
            }
        }
    }
}
//#endif
