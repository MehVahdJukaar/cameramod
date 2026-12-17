package net.mehvahdjukaar.vista.api.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.UUID;

/**
 * One offscreen level render of a view finder feed or a mirror reflection.
 * Mirrors get the lens of the view they are seen from
 */
public record VistaPass(UUID id, RenderTarget canvas, BlockEntity owner, int stackDepth, boolean isMirror,
                        ViewFinderLens lens) {

}
