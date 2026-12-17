package net.mehvahdjukaar.vista.api.client;

import net.mehvahdjukaar.moonlight.api.set.BlocksColorAPI;
import net.mehvahdjukaar.moonlight.api.util.Utils;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.client.VistaRenderTypes;
import net.mehvahdjukaar.vista.integration.CompatHandler;
import net.mehvahdjukaar.vista.integration.supplementaries.SuppCompat;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * How an item looks as a view finder lens. Register it with VistaClientApi.registerLens
 */
public class ViewFinderLens {

    public static final ViewFinderLens DEFAULT = new ViewFinderLens();

    private static final Function<Item, ResourceLocation> TEXTURES_BY_ITEM = Util.memoize(item ->
            VistaMod.res("textures/entity/view_finder/lenses/" + Utils.getID(item).getPath() + ".png"));

    @Nullable
    public ResourceLocation getPostShader(ItemStack stack) {
        DyeColor color = BlocksColorAPI.getColor(stack.getItem());
        if (color != null) return VistaRenderTypes.getColoredShader(color);
        if (CompatHandler.SUPPLEMENTARIES) return SuppCompat.getShaderForItem(stack.getItem());
        return null;
    }

    /**
     * Full path of the texture drawn on the view finder lens model
     */
    public ResourceLocation getTexture(ItemStack stack) {
        return TEXTURES_BY_ITEM.apply(stack.getItem());
    }
}
