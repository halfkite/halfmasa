package io.github.halfmasa.xaerobinding.mixin;

//#if MC >= 1.21.11
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import java.util.Set;
import fi.dy.masa.malilib.render.GuiContext;
import fi.dy.masa.malilib.render.InventoryOverlay;
import fi.dy.masa.malilib.render.InventoryOverlayType;
import io.github.halfmasa.xaerobinding.feature.minihud.PreviewCache;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Container;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Desc;

// Updated MaLiLib releases backported the grid split, retaining the mouse coordinates.
//#if MC < 26.4
@Desc(id = "itemGrid", value = "renderItemStacks", args = {GuiContext.class, Container.class, int.class, int.class, int.class, int.class, int.class, Set.class, double.class, double.class})
//#endif
//#if MC >= 26.4
//$$ @Desc(id = "grid", value = "renderItemStacks", args = {GuiContext.class, Container.class, int.class, int.class, int.class, int.class, int.class, Set.class})
//#else
@Desc(id = "grid", value = "renderInventoryStacks", args = {GuiContext.class, InventoryOverlayType.class, Container.class, int.class, int.class, int.class, int.class, int.class, Set.class, double.class, double.class})
//#endif
@Desc(id = "renderStackAt", value = "renderStackAt", args = {GuiContext.class, ItemStack.class, float.class, float.class, float.class, double.class, double.class})
@Mixin(value = InventoryOverlay.class, remap = false)
public abstract class MiniHudPreviewDrawMixin
{
    @WrapMethod(method = "@Desc(grid)")
    //#if MC >= 26.4
    //$$ private static void halfmasa$gridScope(GuiContext ctx, Container inventory, int x, int y,
    //$$                                        int columns, int start, int max, Set<Integer> disabled, Operation<Void> original)
    //#else
    private static void halfmasa$gridScope(GuiContext ctx, InventoryOverlayType type, Container inventory,
                                           int x, int y, int columns, int start, int max, Set<Integer> disabled,
                                           double mouseX, double mouseY, Operation<Void> original)
    //#endif
    {
        ItemStack previous = PreviewCache.swapDrawingStack(null);
        //#if MC >= 26.4
        //$$ try { original.call(ctx, inventory, x, y, columns, start, max, disabled); }
        //#else
        try { original.call(ctx, type, inventory, x, y, columns, start, max, disabled, mouseX, mouseY); }
        //#endif
        finally { PreviewCache.swapDrawingStack(previous); }
    }

    //#if MC < 26.4
    // Direct callers of the new overload also need their drawing state restored.
    @WrapMethod(method = "@Desc(itemGrid)", require = 0)
    private static void halfmasa$itemGridScope(GuiContext ctx, Container inventory, int x, int y,
            int columns, int start, int max, Set<Integer> disabled, double mouseX, double mouseY, Operation<Void> original)
    {
        ItemStack previous = PreviewCache.swapDrawingStack(null);
        try { original.call(ctx, inventory, x, y, columns, start, max, disabled, mouseX, mouseY); }
        finally { PreviewCache.swapDrawingStack(previous); }
    }

    @WrapOperation(method = {"@Desc(grid)", "@Desc(itemGrid)"}, require = 1, allow = 1,
    //#else
    //$$ @WrapOperation(method = "@Desc(grid)",
    //#endif
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;", remap = true, ordinal = 0))
    private static ItemStack halfmasa$isolateGridItem(ItemStack stack, Operation<ItemStack> original)
    {
        ItemStack isolated = PreviewCache.drawCopy(stack, () -> original.call(stack));
        if (PreviewCache.worldActive()) PreviewCache.swapDrawingStack(isolated);
        return isolated;
    }

    // The generic grid supplies a renderer-owned snapshot. Keep the hover copy upstream.
    @WrapOperation(method = "@Desc(renderStackAt)",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;", remap = true, ordinal = 0))
    private static ItemStack halfmasa$drawItem(ItemStack stack, Operation<ItemStack> original)
    {
        return PreviewCache.worldActive() && PreviewCache.isDrawingStack(stack) ? stack : original.call(stack);
    }

    @WrapOperation(method = "@Desc(renderStackAt)",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;", remap = true, ordinal = 1))
    private static ItemStack halfmasa$drawDecorations(ItemStack stack, Operation<ItemStack> original)
    {
        return PreviewCache.worldActive() && PreviewCache.isDrawingStack(stack) ? stack : original.call(stack);
    }
}
//#endif
