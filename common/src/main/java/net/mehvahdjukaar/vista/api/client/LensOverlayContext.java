package net.mehvahdjukaar.vista.api.client;

import net.mehvahdjukaar.vista.common.view_finder.ViewFinderBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * @param onFeed true when drawn on a tv feed, false when on the player hud
 */
public record LensOverlayContext(ViewFinderBlockEntity tile, Vec3 eye, Quaternionf cameraRot,
                                 float fov, int width, int height,
                                 boolean onFeed) {
}
