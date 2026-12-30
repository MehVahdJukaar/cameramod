package net.mehvahdjukaar.vista.api.client;

import net.mehvahdjukaar.moonlight.api.set.BlocksColorAPI;
import net.mehvahdjukaar.moonlight.api.util.Utils;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.client.VistaRenderTypes;
import net.mehvahdjukaar.vista.common.view_finder.ViewFinderBlockEntity;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.function.Function;

/**
 * How an item looks as a view finder lens. Register it with VistaClientApi.registerLens
 */
public class ViewFinderLens {

    public static final ViewFinderLens DEFAULT = new ViewFinderLens();

    private static final Function<Item, ResourceLocation> TEXTURES_BY_ITEM = Util.memoize(item ->
            VistaMod.res("textures/entity/view_finder/lenses/" + Utils.getID(item).getPath() + ".png"));

    public boolean isFor(ItemStack stack) {
        return false;
    }

    @Nullable
    public ResourceLocation getPostShader(ItemStack stack) {
        DyeColor color = BlocksColorAPI.getColor(stack.getItem());
        if (color != null) return VistaRenderTypes.getColoredShader(color);
        return null;
    }

    /**
     * Full path of the texture drawn on the view finder lens model
     */
    public ResourceLocation getTexture(ItemStack stack) {
        return TEXTURES_BY_ITEM.apply(stack.getItem());
    }

    /**
     * Draws over the picture
     */
    public void renderOverlay(GuiGraphics graphics, LensOverlayContext ctx) {
        renderOverlay(graphics, ctx.tile(), ctx.eye(), ctx.cameraRot(), ctx.fov(), ctx.width(), ctx.height(), ctx.onFeed());
    }

    /**
     * Use above
     */
    @Deprecated(forRemoval = true)
    public void renderOverlay(GuiGraphics graphics, ViewFinderBlockEntity tile, Vec3 eye, Quaternionf cameraRot,
                              float fov, int width, int height, boolean onFeed) {
    }
}
