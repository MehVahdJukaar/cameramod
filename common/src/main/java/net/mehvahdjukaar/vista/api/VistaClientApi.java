package net.mehvahdjukaar.vista.api;

import net.mehvahdjukaar.vista.api.client.IExtraViewRenderer;
import net.mehvahdjukaar.vista.api.client.ViewFinderLens;
import net.mehvahdjukaar.vista.api.client.VistaPass;
import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Stable client public api. Use this class to interact with vista internals
 */
public class VistaClientApi {

    private static final List<IExtraViewRenderer> EXTRA_VIEW_RENDERERS = new CopyOnWriteArrayList<>();
    private static final Map<Item, ViewFinderLens> LENSES = new ConcurrentHashMap<>();

    /**
     * How an item looks as a view finder lens.
     * Call during client init
     * remember to also add to vista:view_finder_lenses tag
     */
    public static void registerLens(Item item, ViewFinderLens lens) {
        LENSES.put(item, lens);
    }

    public static ViewFinderLens getLensFor(ItemStack stack) {
        return LENSES.getOrDefault(stack.getItem(), ViewFinderLens.DEFAULT);
    }

    /**
     * Lens of the view being rendered right now. Be it from pass or from player view finder
     */
    public static ViewFinderLens getActiveLens() {
        return VistaLevelRenderer.getActiveLens();
    }

    /**
     * Call during client init
     */
    public static void registerExtraViewRenderer(IExtraViewRenderer renderer) {
        EXTRA_VIEW_RENDERERS.add(renderer);
    }



    /**
     * Are we currently rendering a mirror or camera view?
     */
    public static boolean isRenderingVistaPass() {
        return VistaLevelRenderer.isRenderingVistaPass();
    }

    /**
     * The feed or mirror pass being rendered right now
     */
    @Nullable
    public static VistaPass getCurrentVistaPass() {
        return VistaLevelRenderer.getCurrentPass();
    }

    /**
     * Is view finder being controlled?
     */
    public static boolean isUsingViewFinder() {
        return ViewFinderController.isActive();
    }


    @ApiStatus.Internal
    public static List<IExtraViewRenderer> getExtraViewRenderers() {
        return EXTRA_VIEW_RENDERERS;
    }

    @ApiStatus.Internal
    public static boolean isOtherModRenderingExtraView() {
        for (var r : EXTRA_VIEW_RENDERERS) {
            if (r.isRenderingExtraView()) return true;
        }
        return false;
    }
}
