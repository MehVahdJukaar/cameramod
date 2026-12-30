package net.mehvahdjukaar.vista.api;

import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.common.tv.IntAnimationState;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * Interface version of TVBlockEntity. Just for cleaner api
 */
@ApiStatus.NonExtendable
public interface ITvAccess {

    /**
     * Unique per screen. Lowercase, so it can go in a texture id
     */
    String getScreenId();

    @Nullable
    @Deprecated(forRemoval = true)
    default BlockEntity asBlockEntity() {
        return null;
    }

    Level getTvLevel();

    int getPlaybackTicks();

    Vec2i getScreenPixelSize();

    Vec3 getSpeakerSourcePos();

    boolean hasSpeaker();

    boolean isPaused();

    boolean showsTime();

    @ApiStatus.Internal
    IntAnimationState getFadeAnimation();

    @ApiStatus.Internal
    IntAnimationState getNoiseAnimation(float partialTick);
}
