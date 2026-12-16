package net.mehvahdjukaar.vista.api.client;

import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;

/**
 * Stable client public api. Use this class to interact with vista internals
 */
public class VistaClientApi {

    /**
     * Are we currently rendering a mirror or camera view?
     */
    public static boolean isRenderingFeed() {
        return VistaLevelRenderer.isRenderingLiveFeed();
    }

    /**
     * Is view finder being controlled
     */
    public static boolean isUsingViewFinder() {
        return ViewFinderController.isActive();
    }
}
