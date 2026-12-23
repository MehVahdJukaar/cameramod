package net.mehvahdjukaar.vista.api.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.vista.client.video_source.IdleVideoSources;
import net.mehvahdjukaar.vista.common.tv.TVBlockEntity;
import org.jetbrains.annotations.NotNull;

/**
 * How to play something. client only
 * Register with VistaClientApi.registerVideoSource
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
    default void updateAudio(TVBlockEntity tv, boolean playing) {
    }

    default boolean isPlayingMusic(TVBlockEntity tv) {
        return false;
    }

    default ScreenFit getScreenFit() {
        return ScreenFit.FILL;
    }
}
