package net.mehvahdjukaar.vista.client.video_source;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.VistaModClient;
import net.mehvahdjukaar.vista.client.textures.ScreenFit;
import net.mehvahdjukaar.vista.client.textures.TvScreenVertexConsumers;
import net.mehvahdjukaar.vista.common.broadcast.VideoContent;
import net.mehvahdjukaar.vista.common.tv.IntAnimationState;
import net.mehvahdjukaar.vista.common.tv.TVBlockEntity;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

//how to play something. client only
public interface IVideoSource {

    IVideoSource EMPTY = new Empty();
    IVideoSource NO_ENERGY = new NoEnergy();
    IVideoSource NO_SIGNAL = new NoSignal();

    @NotNull
    VertexConsumer getVideoFrameBuilder(
            TVBlockEntity tv, float partialTick, MultiBufferSource buffer,
            boolean shouldUpdate, Vec2i screenSize, Vec2i pixelEffectRes,
            int videoAnimationTick, boolean paused,
            IntAnimationState switchAnim, IntAnimationState staticAnim, boolean showsTime);

    default void updateAudio(TVBlockEntity tv, boolean playing) {
    }

    default boolean isPlayingMusic(TVBlockEntity tv) {
        return false;
    }

    static void notifyNearbyDancers(TVBlockEntity tv, boolean playing) {
        Minecraft mc = Minecraft.getInstance();
        Level level = tv.getLevel();
        AABB hearingArea = tv.getScreenBlocksBox().inflate(3);
        //shoulder birds only hear it through LevelRenderer
        for (Player player : level.getEntitiesOfClass(Player.class, hearingArea)) {
            mc.levelRenderer.notifyNearbyEntities(level, tv.getNearestScreenTile(player.position()), playing);
        }
        for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, hearingArea)) {
            mob.setRecordPlayingNearby(tv.getNearestScreenTile(mob.position()), playing);
        }
    }

    default ScreenFit getScreenFit() {
        return ScreenFit.FILL;
    }

    static IVideoSource fromUrl(String url) {
        if (url.isBlank() || !ClientConfigs.isSafeUrl(url)) {
            return NO_SIGNAL;
        }
        return new WebUrlVideoSource(url);
    }

    static IVideoSource create(VideoContent content) {
        return switch (content) {
            case VideoContent.None none -> EMPTY;
            case VideoContent.Noise noise -> NO_SIGNAL;
            case VideoContent.Live live -> new BroadcastVideoSource(live.feedId());
            case VideoContent.Cassette cassette -> new CassetteTapeVideoSource(cassette.tape());
            case VideoContent.Pictures pictures -> new PictureTapeVideoSource(pictures.content());
            case VideoContent.Url url -> fromUrl(url.url());
        };
    }

    class Empty implements IVideoSource {

        @Override
        public @NotNull VertexConsumer getVideoFrameBuilder(
                TVBlockEntity tv, float partialTick, MultiBufferSource buffer,
                boolean shouldUpdate, Vec2i screenSize, Vec2i pixelEffectRes,
            int videoAnimationTick, boolean paused,
            IntAnimationState switchAnim, IntAnimationState staticAnim, boolean showsTime) {

            if (TvScreenVertexConsumers.isProjecting()) {
                return TvScreenVertexConsumers.getWhiteVC(buffer, pixelEffectRes);
            }
            if (VistaModClient.isFFmpegDownloading()) {
                int progress = VistaModClient.getFFmpegDownloadProgress();
                if (progress >= 0) {
                    return TvScreenVertexConsumers.getDownloadingVc(buffer, pixelEffectRes, progress, switchAnim);
                }
            }
            return TvScreenVertexConsumers.getBarsVC(buffer, pixelEffectRes, switchAnim);
        }
    }

    class NoEnergy implements IVideoSource {

        @Override
        public @NotNull VertexConsumer getVideoFrameBuilder(
                TVBlockEntity tv, float partialTick, MultiBufferSource buffer,
                boolean shouldUpdate, Vec2i screenSize, Vec2i pixelEffectRes,
                int videoAnimationTick, boolean paused,
                IntAnimationState switchAnim, IntAnimationState staticAnim, boolean showsTime) {

            return TvScreenVertexConsumers.getNoEnergyVC(buffer, pixelEffectRes, switchAnim);
        }
    }

    class NoSignal implements IVideoSource {
        @Override
        public @NotNull VertexConsumer getVideoFrameBuilder(
                TVBlockEntity tv, float partialTick, MultiBufferSource buffer,
                boolean shouldUpdate, Vec2i screenSize, Vec2i pixelEffectRes,
                int videoAnimationTick, boolean paused,
                IntAnimationState switchAnim, IntAnimationState staticAnim, boolean showsTime) {

            return TvScreenVertexConsumers.getNoiseVC(buffer, pixelEffectRes, switchAnim);
        }
    }
}
