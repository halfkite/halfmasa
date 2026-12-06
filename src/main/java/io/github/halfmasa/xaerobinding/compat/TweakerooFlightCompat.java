package io.github.halfmasa.xaerobinding.compat;

//#if MC >= 1.21.1
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.Entity;

public final class TweakerooFlightCompat
{
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("tweakeroo");

    private TweakerooFlightCompat() {}

    public static boolean isFreeCamera(Entity entity)
    {
        return LOADED && entity != null
                && entity.getClass().getName().equals("fi.dy.masa.tweakeroo.util.CameraEntity");
    }

}
//#endif
