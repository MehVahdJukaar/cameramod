package net.mehvahdjukaar.vista.client.platform;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.Event;
import net.mehvahdjukaar.vista.client.web.audio.FFmpegAudioTrack;
import net.mehvahdjukaar.vista.client.web.audio.TvSpeakerSoundInstance;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class VistaClientPlatStuffImpl {

    //dumb
    private static final Map<Event<?>, Object> EMPTY_RENDER_EVENT_INVOKERS = Map.of(
            WorldRenderEvents.START, (WorldRenderEvents.Start) c -> {
            },
            WorldRenderEvents.AFTER_SETUP, (WorldRenderEvents.AfterSetup) c -> {
            },
            WorldRenderEvents.BEFORE_ENTITIES, (WorldRenderEvents.BeforeEntities) c -> {
            },
            WorldRenderEvents.AFTER_ENTITIES, (WorldRenderEvents.AfterEntities) c -> {
            },
            WorldRenderEvents.BEFORE_DEBUG_RENDER, (WorldRenderEvents.DebugRender) c -> {
            },
            WorldRenderEvents.AFTER_TRANSLUCENT, (WorldRenderEvents.AfterTranslucent) c -> {
            },
            WorldRenderEvents.LAST, (WorldRenderEvents.Last) c -> {
            },
            WorldRenderEvents.END, (WorldRenderEvents.End) c -> {
            });

    public static void dispatchRenderStageAfterLevel(Minecraft mc, PoseStack poseStack, Camera camera,
                                                     Matrix4f modelViewMatrix, Matrix4f projMatrix) {
    }

    @Nullable
    public static Object getEmptyRenderEventInvoker(Event<?> event) {
        return EMPTY_RENDER_EVENT_INVOKERS.get(event);
    }

    public static TvSpeakerSoundInstance createTvSpeakerSound(FFmpegAudioTrack track, Vec3 pos, double startSeconds) {
        return new TvSpeakerSoundInstance(track, pos, startSeconds) {
            @Override
            public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary loader, ResourceLocation id, boolean repeatInstantly) {
                return CompletableFuture.completedFuture(this);
            }
        };
    }
}
