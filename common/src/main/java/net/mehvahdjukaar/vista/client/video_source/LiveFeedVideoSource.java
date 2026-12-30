package net.mehvahdjukaar.vista.client.video_source;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.api.ITvAccess;
import net.mehvahdjukaar.vista.api.VistaClientApi;
import net.mehvahdjukaar.vista.api.client.IVideoSource;
import net.mehvahdjukaar.vista.api.client.ScreenOverlay;
import net.mehvahdjukaar.vista.api.client.TvScreenContext;
import net.mehvahdjukaar.vista.client.textures.perspective.LiveFeedTexture;
import net.mehvahdjukaar.vista.client.textures.perspective.LiveFeedTexturesManager;
import net.mehvahdjukaar.vista.client.textures.web.IWebTexture;
import net.mehvahdjukaar.vista.common.sound.ViewFinderSoundQueue;
import net.mehvahdjukaar.vista.common.view_finder.ViewFinderBlockEntity;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.minecraft.client.Minecraft;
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
    private final Map<ITvAccess, Long> soundCursorByTv = new WeakHashMap<>();
    private final Map<ITvAccess, Float> loudnessByTv = new WeakHashMap<>();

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
    public void updateAudio(ITvAccess tv, boolean playing) {
        //forgor the cursor so a tv that comes back doesnt replay old sounds
        if (!playing || !ClientConfigs.AUDIO_MODE.get().isOn(tv.hasSpeaker())) {
            soundCursorByTv.remove(tv);
            loudnessByTv.remove(tv);
            return;
        }
        loudnessByTv.computeIfPresent(tv, (t, f) -> f * 0.75f);
        ViewFinderSoundQueue queue = viewFinder.getSoundQueue();
        var cursor = soundCursorByTv.put(tv, queue.getAdded());
        Vec3 speakerPos = tv.getSpeakerSourcePos();
        if (cursor == null || IWebTexture.distanceToCamera(speakerPos) > IWebTexture.SPEAKER_RANGE) {
            return;
        }

        float volumeScale = ClientConfigs.AUDIO_VOLUME.get().floatValue();
        queue.forEachSince(cursor, s -> {
            Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(
                    s.sound().value(), SoundSource.BLOCKS, s.volume() * volumeScale, s.pitch(),
                    RandomSource.create(s.seed()), speakerPos.x, speakerPos.y, speakerPos.z));
            loudnessByTv.merge(tv, Math.min(1, s.volume()), Math::max);
        });
    }

    @Override
    public float getLoudness(ITvAccess tv) {
        return loudnessByTv.getOrDefault(tv, 0F);
    }

    @Nullable
    public ResourceLocation getPostShader() {
        return postShader;
    }

    @Override
    public @NotNull VertexConsumer getScreenVertexConsumer(TvScreenContext ctx) {

        Vec2i screenSize = ctx.tv().getScreenPixelSize();
        if (textureHandle == null || !lastScreenSize.equals(screenSize)) {
            this.textureHandle = LiveFeedTexturesManager.createHandle(
                    viewFinder.getBroadcastUUID(), screenSize);
            this.lastScreenSize = screenSize;
        }
        LiveFeedTexture tex = textureHandle.getTexture(postShader, ctx.shouldUpdate(), ctx.tv().showsTime());

        VertexConsumer vc = null;
        if (tex != null && tex.hasRendered()) {
            ScreenOverlay overlay = tex.getOverlay(ctx.tv().isPaused());
            ResourceLocation textureLocation = tex.getTextureLocation();
            vc = ctx.getTexture(textureLocation, overlay);
        }
        if (vc == null) {
            vc = ctx.getNoise();
        }
        return vc;
    }

}
