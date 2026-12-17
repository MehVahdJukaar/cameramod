package net.mehvahdjukaar.vista.api.client;

import net.minecraft.client.Camera;
import org.joml.Matrix4f;

/**
 * This is for mods that render extra views of the world themselves such as portals
 */
public interface IExtraViewRenderer {

    /**
     * Wraps a whole vista pass. Not calling passRenderer skips it.
     * Vista skips passes whose owner isnt in the current client level, so switch to it here if you can.
     */
    default void wrapPassRenderer(VistaPass pass, Runnable passRenderer) {
        passRenderer.run();
    }

    /**
     * Only wraps the inner level render part of a vista pass
     * Generally not needed, use above
     */
    default void wrapLevelRenderer(VistaPass pass, Camera camera, Matrix4f view, Matrix4f projection,
                                   Runnable levelRenderer) {
        levelRenderer.run();
    }

    /**
     * True while you are rendering an extra view so vista can skip its main pass only logic.
     */
    default boolean isRenderingExtraView() {
        return false;
    }

    /**
     * React to view finder camera setup
     */
    default void onViewFinderCameraSetup(Camera camera) {
    }
}
