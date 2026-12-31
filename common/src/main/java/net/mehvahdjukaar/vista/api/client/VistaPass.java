package net.mehvahdjukaar.vista.api.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One offscreen level render of a view finder feed or a mirror reflection.
 * Mirrors get the lens of the view they are seen from
 * Owner is usually a block entity
 * <p>
 * Do not instantiate this, constructor is internal
 */
public record VistaPass(UUID id, RenderTarget canvas, Object viewOwner, Level level, int stackDepth, Kind kind,
                        ViewFinderLens lens) {

    @Nullable
    @Deprecated(forRemoval = true)
    public BlockEntity owner() {
        return viewOwner instanceof BlockEntity be ? be : null;
    }

    public boolean isMirror() {
        return kind == Kind.MIRROR;
    }

    public boolean isFeed() {
        return kind == Kind.FEED;
    }

    @ApiStatus.Internal
    public enum Kind {
        FEED, MIRROR, RIFT, OTHER
    }
}
