//#if MC >= 1.21.1
package io.github.halfmasa.xaerobinding.favorites;

import fi.dy.masa.malilib.gui.button.IButtonActionListener;
import fi.dy.masa.malilib.config.IConfigBase;
import fi.dy.masa.malilib.gui.GuiConfigsBase;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import fi.dy.masa.malilib.gui.interfaces.IKeybindConfigGui;
//#if MC >= 1.21.11
import fi.dy.masa.malilib.render.GuiContext;
//#else
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
import fi.dy.masa.malilib.util.StringUtils;
import io.github.halfmasa.xaerobinding.config.Configs;
import net.minecraft.locale.Language;
//#if MC >= 26.3
import fi.dy.masa.malilib.util.input.ScanCodes;
//#else
//$$ import com.mojang.blaze3d.platform.InputConstants;
//#endif

/** Refreshes the star when membership or the language changes. */
public final class MasaFavoriteButton extends ButtonGeneric
{
    //#if MC >= 26.3
    public static final int LEFT_MOUSE = ScanCodes.OFFSET_MOUSE_LEFT;
    //#else
    //$$ public static final int LEFT_MOUSE = InputConstants.MOUSE_BUTTON_LEFT;
    //#endif
    public static int size() { return Configs.MASA_FAVORITES_STAR_SIZE.getIntegerValue(); }
    public static int space() { return size() + 2; }
    private final IConfigBase config;
    private final String mod;
    private boolean saveFailed;
    private Language labelLanguage;
    private int labelRevision = -1;
    private boolean labelFavorite;
    private boolean labelSaveFailed;

    public MasaFavoriteButton(int x, int y, IKeybindConfigGui host, IConfigBase config, Runnable onChanged)
    {
        super(x, y, size(), size(), "");
        this.setRenderDefaultBackground(false);
        this.config = config;
        this.mod = host.getModId();
        this.updateLabel();
        this.setActionListener((IButtonActionListener) (button, mouse) -> {
            if (mouse != LEFT_MOUSE) return;
            var entry = MasaConfigCatalog.lookup(config);
            if (entry == null)
            {
                if (host instanceof GuiConfigsBase screen) MasaConfigCatalog.indexPage(screen);
                entry = MasaConfigCatalog.observe(this.mod, config);
            }
            var store = MasaFavoritesStore.get();
            this.saveFailed = entry == null || !store.setFavorite(entry.key(), !store.contains(entry.key()));
            this.updateLabel();
            if (!this.saveFailed) onChanged.run();
        });
    }

    public static boolean isShown(IKeybindConfigGui host)
    {
        return io.github.halfmasa.xaerobinding.config.Configs.MASA_FAVORITES.getBooleanValue() &&
                (host instanceof MasaFavoritesScreen ||
                        io.github.halfmasa.xaerobinding.config.Configs.MASA_FAVORITES_SHOW_STARS.getBooleanValue());
    }

    private boolean updateLabel()
    {
        Language language = Language.getInstance();
        int revision = MasaFavoritesStore.get().revision();
        if (language == this.labelLanguage && revision == this.labelRevision && this.saveFailed == this.labelSaveFailed)
            return this.labelFavorite;
        boolean favorite = MasaConfigCatalog.isFavorite(this.mod, this.config);
        var entry = MasaConfigCatalog.lookup(this.config);
        this.labelLanguage = language;
        this.labelRevision = revision;
        this.labelFavorite = favorite;
        this.labelSaveFailed = this.saveFailed;
        this.setDisplayString(favorite ? "\u2605" : "\u2606");
        String source = entry == null ? this.mod : entry.modId();
        IConfigBase identity = entry == null ? this.config : entry.identity();
        this.setHoverStrings(source + ": " + identity.getConfigGuiDisplayName(),
                StringUtils.translate(this.saveFailed ? "halfmasa.gui.favorites.save_failed" : favorite
                        ? "halfmasa.gui.favorites.remove" : "halfmasa.gui.favorites.add"));
        return favorite;
    }

    @Override
    //#if MC >= 1.21.11
    //#if MC >= 26.4
    //$$ public void render(GuiContext context, boolean selected)
    //#else
    public void render(GuiContext context, int mouseX, int mouseY, boolean selected)
    //#endif
    //#elseif MC >= 1.21.8
    //$$ public void render(GuiGraphics context, int mouseX, int mouseY, boolean selected)
    //#else
    //$$ public void render(int mouseX,int mouseY,boolean selected,GuiGraphics context)
    //#endif
    {
        //#if MC >= 26.4
        //$$ int mouseX = context.mouseX();
        //$$ int mouseY = context.mouseY();
        //#endif
        boolean favorite = this.updateLabel();
        int color = (favorite ? Configs.MASA_FAVORITES_STAR_COLOR : Configs.MASA_FAVORITES_EMPTY_STAR_COLOR).getIntegerValue();
        String glyph = favorite ? "★" : "☆";
        float scale = this.getWidth() / 20.0F;
        float x = this.getX() + (this.getWidth() - this.getStringWidth(glyph) * scale) / 2;
        float y = this.getY() + (this.getHeight() - 8 * scale) / 2;
        var pose = context.pose();
        //#if MC >= 1.21.8
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);
        //#else
        //$$ pose.pushPose();
        //$$ pose.translate(x, y, 0);
        //$$ pose.scale(scale, scale, 1);
        //#endif
        try
        {
            //#if MC >= 1.21.11
            this.drawStringWithShadow(context, 0, 0, color, glyph);
            //#else
            //$$ context.drawString(net.minecraft.client.Minecraft.getInstance().font, glyph, 0, 0, color, true);
            //#endif
        }
        finally
        {
            //#if MC >= 1.21.8
            pose.popMatrix();
            //#else
            //$$ pose.popPose();
            //#endif
        }
    }
}
//#endif
