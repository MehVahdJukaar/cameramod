package net.mehvahdjukaar.vista.client.video_source;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.vista.VistaModClient;
import net.mehvahdjukaar.vista.api.ITvAccess;
import net.mehvahdjukaar.vista.api.client.IVideoSource;
import net.mehvahdjukaar.vista.api.client.ScreenOverlay;
import net.mehvahdjukaar.vista.api.client.TvScreenContext;
import net.mehvahdjukaar.vista.client.textures.web.IWebTexture;
import net.mehvahdjukaar.vista.client.textures.web.WebTexturesManager;
import net.mehvahdjukaar.vista.client.web.MediaError;
import net.mehvahdjukaar.vista.client.web.MediaStatus;
import net.mehvahdjukaar.vista.client.web.UrlUtils;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.net.URI;

public class WebUrlVideoSource implements IVideoSource {
    @Nullable
    private final URI uri;

    public WebUrlVideoSource(String url) {
        this.uri = UrlUtils.createUri(url);
    }

    public static IVideoSource fromUrl(String url) {
        if (url.isBlank() || !ClientConfigs.isSafeUrl(url)) {
            return IVideoSource.NO_SIGNAL;
        }
        return new WebUrlVideoSource(url);
    }

    @Override
    public @NotNull VertexConsumer getScreenVertexConsumer(TvScreenContext ctx) {

        boolean noLinkSet = uri == null;
        if (noLinkSet) {
            return ctx.getNoise();
        }

        ITvAccess tv = ctx.tv();
        int playbackTicks = tv.getPlaybackTicks();
        IWebTexture texture = WebTexturesManager.getTexture(uri, tv.getScreenId(), tv.getScreenPixelSize());
        MediaStatus state = texture.uploadFrameAtTime(playbackTicks, ctx.partialTick(), tv.isPaused());
        ScreenOverlay overlay = ScreenOverlay.NONE;
        if (state == MediaStatus.CLOSED) {
            overlay = ScreenOverlay.DISCONNECT;
        }

        if (state == MediaStatus.FAILED) {
            ResourceLocation errorScreen = errorScreen(texture.getError());
            if (errorScreen != null) {
                return ctx.getAnimation(errorScreen, 0, ScreenOverlay.NONE);
            }
            return ctx.getNoise();
        } else if (state == MediaStatus.LOADING) {

            if (VistaModClient.isFFmpegDownloading()) {
               int ffmpegProg = VistaModClient.getFFmpegDownloadProgress();
                if (ffmpegProg >= 0) {
                    return ctx.getDownloadBar(ffmpegProg);
                }
            }

            int progress = texture.getDownloadProgress();
            if (progress >= 0) {
                return ctx.getDownloadBar(progress);
            }
            if (texture.isRetrying()) {
                return ctx.getAnimation(VistaModClient.RETRYING_SCREEN, playbackTicks, ScreenOverlay.NONE);
            }
            return ctx.getAnimation(VistaModClient.BLACK_LOADING_SCREEN, playbackTicks, ScreenOverlay.NONE);
        }
        if (state == MediaStatus.BUFFERING) {
            overlay = ScreenOverlay.LOADING;
        }
        if (tv.isPaused()) {
            overlay = ScreenOverlay.PAUSE;
        }
        if (texture.isAudioOnly()) {
            return ctx.getAnimation(VistaModClient.AUDIO_ONLY_SCREEN, playbackTicks, overlay);
        }

        ResourceLocation textureId = texture.getTextureLocation();

        return ctx.getTexture(textureId, overlay);

    }

    @Override
    public void updateAudio(ITvAccess tv, boolean playing) {
        if (uri == null) return;
        //only what the renderer already made, a tv that never drew must not start a download from here
        IWebTexture texture = WebTexturesManager.getTextureIfPresent(uri, tv.getScreenId(), tv.getScreenPixelSize());
        boolean audible = playing && ClientConfigs.AUDIO_MODE.get().isOn(tv.hasSpeaker()) && !isSoundMuted();
        if (texture != null) texture.updateAudio(tv, audible);
    }

    private static boolean isSoundMuted() {
        Options options = Minecraft.getInstance().options;
        return options.getSoundSourceVolume(SoundSource.MASTER) <= 0 || options.getSoundSourceVolume(SoundSource.BLOCKS) <= 0;
    }

    @Override
    public boolean isPlayingMusic(ITvAccess tv) {
        if (uri == null) return false;
        IWebTexture texture = WebTexturesManager.getTextureIfPresent(uri, tv.getScreenId(), tv.getScreenPixelSize());
        return texture != null && texture.isPlayingLoudAudio();
    }

    @Override
    public float getLoudness(ITvAccess tv) {
        if (uri == null) return 0;
        IWebTexture texture = WebTexturesManager.getTextureIfPresent(uri, tv.getScreenId(), tv.getScreenPixelSize());
        if (texture == null) {
            return 0;
        }
        return texture.getLoudness();
    }

    @Nullable
    private static ResourceLocation errorScreen(MediaError error) {
        return switch (error) {
            case FORBIDDEN -> VistaModClient.FORBIDDEN_SCREEN;
            case NOT_FOUND -> VistaModClient.NOT_FOUND_SCREEN;
            case BAD_LINK -> VistaModClient.BAD_LINK_SCREEN;
            case NO_FFMPEG, NONE -> null;
        };
    }
}
