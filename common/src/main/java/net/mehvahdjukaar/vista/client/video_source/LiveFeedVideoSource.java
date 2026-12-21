package net.mehvahdjukaar.vista.client.video_source;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.api.VistaClientApi;
import net.mehvahdjukaar.vista.client.CrtOverlay;
import net.mehvahdjukaar.vista.client.textures.TvScreenVertexConsumers;
import net.mehvahdjukaar.vista.client.textures.perspective.LiveFeedTexture;
import net.mehvahdjukaar.vista.client.textures.perspective.LiveFeedTexturesManager;
import net.mehvahdjukaar.vista.client.textures.web.IWebTexture;
import net.mehvahdjukaar.vista.common.sound.ViewFinderSoundQueue;
import net.mehvahdjukaar.vista.common.tv.IntAnimationState;
import net.mehvahdjukaar.vista.common.tv.TVBlockEntity;
import net.mehvahdjukaar.vista.common.view_finder.ViewFinderBlockEntity;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

public class LiveFeedVideoSource implements IVideoSource {

    private final ViewFinderBlockEntity viewFinder;
    private LiveFeedTexturesManager.Handle textureHandle;
    private Vec2i lastScreenSize = Vec2i.ZERO;
    private ResourceLocation postShader = null;
    private final Map<TVBlockEntity, Long> soundCursorByTv = new WeakHashMap<>();

    public LiveFeedVideoSource(ViewFinderBlockEntity viewFinder) {
        this.viewFinder = viewFinder;
    }

    public void onItemChanged() {
        ItemStack lens = viewFinder.getDisplayedItem();
        if (lens.isEmpty()) {
            this.postShader = null;
        } else {
            this.postShader = VistaClientApi.getLensFor(lens).getPostShader(lens);
        }
    }


    @Override
    public void updateAudio(TVBlockEntity tv, boolean playing) {
        //forgor the cursor so a tv that comes back doesnt replay old sounds
        if (!playing || !ClientConfigs.AUDIO_MODE.get().isOn(tv.hasSpeaker())) {
            soundCursorByTv.remove(tv);
            return;
        }
        ViewFinderSoundQueue queue = viewFinder.getSoundQueue();
        var cursor = soundCursorByTv.put(tv, queue.getAdded());
        Vec3 speakerPos = tv.getSpeakerSourcePos();
        if (cursor == null || IWebTexture.distanceToCamera(speakerPos) > IWebTexture.SPEAKER_RANGE) {
            return;
        }

        float volumeScale = ClientConfigs.AUDIO_VOLUME.get().floatValue();
        queue.forEachSince(cursor, s -> Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(
                s.sound().value(), SoundSource.BLOCKS, s.volume() * volumeScale, s.pitch(),
                RandomSource.create(s.seed()), speakerPos.x, speakerPos.y, speakerPos.z)));
    }

    @Nullable
    public ResourceLocation getPostShader() {
        return postShader;
    }

    @Override
    public @NotNull VertexConsumer getVideoFrameBuilder(
            TVBlockEntity tv, float partialTick, MultiBufferSource buffer, boolean shouldUpdate,
            Vec2i screenSize, Vec2i pixelEffectRes,
            int videoAnimationTick, boolean paused,
            IntAnimationState switchAnim, IntAnimationState staticAnim,
            boolean showsTime) {

        if (textureHandle == null || !lastScreenSize.equals(screenSize)) {
            this.textureHandle = LiveFeedTexturesManager.createHandle(
                    viewFinder.getBroadcastUUID(), screenSize);
            this.lastScreenSize = screenSize;
        }
        LiveFeedTexture tex = textureHandle.getTexture(postShader, shouldUpdate, showsTime);

        VertexConsumer vc = null;
        if (tex != null && tex.hasRendered()) {
            CrtOverlay overlay = tex.getOverlay(paused);
            ResourceLocation textureLocation = tex.getTextureLocation();
            vc = TvScreenVertexConsumers.getSingleTextureVC(buffer, textureLocation,
                    overlay, pixelEffectRes, switchAnim, staticAnim);
        }
        if (vc == null) {
            vc = TvScreenVertexConsumers.getNoiseVC(buffer, pixelEffectRes, switchAnim);
        }
        return vc;
    }

}
