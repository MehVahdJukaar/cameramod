package net.mehvahdjukaar.vista.api.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.vista.api.ITvAccess;
import net.mehvahdjukaar.vista.client.video_source.IdleVideoSources;
import org.jetbrains.annotations.NotNull;

/**
 * How to play something. client only
 * Register with VistaClientApi.registerVideoSource
 * a new one is made on every tv update, even pause, so keep heavy stuff somewhere else
 */
public interface IVideoSource {

    IVideoSource EMPTY = new IdleVideoSources.Empty();
    IVideoSource NO_SIGNAL = new IdleVideoSources.NoSignal();

    @NotNull
    VertexConsumer getScreenVertexConsumer(TvScreenContext ctx);

    /**
     * Called every client tick, even if the screen isnt visible.
     * Stop your sounds when not playing, its also called like that when the tv is done with this
     */
    default void updateAudio(ITvAccess tv, boolean playing) {
    }

    default boolean isPlayingMusic(ITvAccess tv) {
        return false;
    }

    /**
     * Normalized
     */
    default float getLoudness(ITvAccess tv) {
        if (isPlayingMusic(tv)) {
            return 0.5f;
        } else {
            return 0;
        }
    }

    default ScreenFit getScreenFit() {
        return ScreenFit.FILL;
    }
}
