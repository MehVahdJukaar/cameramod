package net.mehvahdjukaar.vista.client.video_source;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.vista.VistaModClient;
import net.mehvahdjukaar.vista.api.client.IVideoSource;
import net.mehvahdjukaar.vista.api.client.ScreenOverlay;
import net.mehvahdjukaar.vista.api.client.TvScreenContext;
import net.mehvahdjukaar.vista.client.textures.TvScreenVertexConsumers;
import org.jetbrains.annotations.NotNull;

public class IdleVideoSources {

    public static final IVideoSource NO_ENERGY = new NoEnergy();

    public static class Empty implements IVideoSource {

        @Override
        public @NotNull VertexConsumer getScreenVertexConsumer(TvScreenContext ctx) {

            if (TvScreenVertexConsumers.isProjecting()) {
                return TvScreenVertexConsumers.getWhiteVC(ctx.buffer(), ctx.crtEffectResolution());
            }
            if (VistaModClient.isFFmpegDownloading()) {
                int progress = VistaModClient.getFFmpegDownloadProgress();
                if (progress >= 0) {
                    return ctx.getDownloadBar(progress);
                }
            }
            return ctx.getAnimation(VistaModClient.BARS_SCREEN, 0, ScreenOverlay.NONE);
        }
    }

    private static class NoEnergy implements IVideoSource {

        @Override
        public @NotNull VertexConsumer getScreenVertexConsumer(TvScreenContext ctx) {

            return ctx.getAnimation(VistaModClient.NO_ENERGY_SCREEN, 0, ScreenOverlay.NONE);
        }
    }

    public static class NoSignal implements IVideoSource {
        @Override
        public @NotNull VertexConsumer getScreenVertexConsumer(TvScreenContext ctx) {

            return ctx.getNoise();
        }
    }
}
