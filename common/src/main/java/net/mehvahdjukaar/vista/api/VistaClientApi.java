package net.mehvahdjukaar.vista.api;

import net.mehvahdjukaar.vista.api.client.IExtraViewRenderer;
import net.mehvahdjukaar.vista.api.client.VistaPass;
import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Stable client public api. Use this class to interact with vista internals
 */
public class VistaClientApi {

    private static final List<IExtraViewRenderer> EXTRA_VIEW_RENDERERS = new CopyOnWriteArrayList<>();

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
     * Is view finder being controlled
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
