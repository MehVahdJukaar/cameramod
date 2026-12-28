package net.mehvahdjukaar.vista.api.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.api.ITvAccess;
import net.mehvahdjukaar.vista.client.textures.TvScreenVertexConsumers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;

/**
 * @param crtEffectResolution resolution of the crt pixels, not of your image. Tv only
 * @param shouldUpdate false when paused, too far or hidden
 */
public record TvScreenContext(ITvAccess tv, MultiBufferSource buffer,
                              float partialTick, boolean shouldUpdate, Vec2i crtEffectResolution) {

    /**
     * Any texture of the texture manager
     */
    public VertexConsumer getTexture(ResourceLocation texture) {
        return getTexture(texture, getPauseOverlay());
    }

    public VertexConsumer getTexture(ResourceLocation texture, ScreenOverlay overlay) {
        return TvScreenVertexConsumers.getSingleTextureVC(buffer, texture, overlay, crtEffectResolution,
                tv.getFadeAnimation(), tv.getNoiseAnimation(partialTick));
    }

    /**
     * animated png or JIF from the textures/cassette_tape folder by id
     */
    public VertexConsumer getAnimation(ResourceLocation id) {
        return getAnimation(id, tv.getPlaybackTicks(), getPauseOverlay());
    }

    public VertexConsumer getAnimation(ResourceLocation id, int tick, ScreenOverlay overlay) {
        return TvScreenVertexConsumers.getAnimatedStripVC(buffer, id, crtEffectResolution, tick, overlay,
                tv.getFadeAnimation(), tv.getNoiseAnimation(partialTick));
    }

    public VertexConsumer getDownloadBar(int percent) {
        return TvScreenVertexConsumers.getDownloadingVc(buffer, crtEffectResolution, percent, tv.getFadeAnimation());
    }

    public VertexConsumer getNoise() {
        return TvScreenVertexConsumers.getNoiseVC(buffer, crtEffectResolution, tv.getFadeAnimation());
    }


    private ScreenOverlay getPauseOverlay() {
        if (tv.isPaused()) {
            return ScreenOverlay.PAUSE;
        }
        return ScreenOverlay.NONE;
    }
}
