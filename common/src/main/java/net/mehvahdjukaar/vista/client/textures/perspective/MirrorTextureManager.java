package net.mehvahdjukaar.vista.client.textures.perspective;

import net.mehvahdjukaar.moonlight.api.client.texture_renderer.DynamicTextureRenderer;
import net.mehvahdjukaar.moonlight.api.client.util.LOD;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.client.AdaptiveUpdateScheduler;
import net.mehvahdjukaar.vista.common.mirror.MirrorBlockEntity;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.mehvahdjukaar.vista.integration.sable.SableCompatClient;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

public class MirrorTextureManager {

    private static final Map<UUID, MirrorReflectionTexture> SHOWN_TEXTURES = new HashMap<>();

    @Nullable
    private static AdaptiveUpdateScheduler<ResourceLocation> scheduler;

    public static final Supplier<AdaptiveUpdateScheduler<ResourceLocation>> SCHEDULER = () -> {
        if (scheduler == null) {
            scheduler = AdaptiveUpdateScheduler.builder()
                    .maxUpdatesPerSecond(ClientConfigs.MIRROR_MAX_UPDATE_FPS.get())
                    .minUpdatesPerSecond(ClientConfigs.MIRROR_MIN_UPDATE_FPS.get())
                    .budgetMsPerFrame(ClientConfigs.MIRROR_THROTTLING_UPDATE_MS.get())
                    .evictUnseenAfterSeconds(5)
                    .slowDownBelowFps(60)
                    .build();
        }
        return scheduler;
    };

    public static void resetScheduler() {
        scheduler = null;
    }

    private static int scaledResolution(int baseSize, int depth, int lod) {
        int scaled = baseSize * ClientConfigs.MIRROR_RESOLUTION_SCALE.get();
        if (depth > 0) {
            double divider = Math.pow(ClientConfigs.MIRROR_RECURSION_RES_DIVIDER.get(), depth);
            scaled = (int) (scaled / divider);
        }
        scaled >>= lod;
        return Math.max(1, scaled);
    }

    // Texture resolution LOD, halving per level. Does not touch MIRROR_RENDER_DISTANCE.
    //a distant mirror still renders its full scene, just into a smaller target.
    public static int distanceLod(LOD lod) {
        if (lod.within(24)) return 0;
        if (lod.within(40)) return 1;
        return 2;
    }

    public static int distanceLod(MirrorBlockEntity mirror) {
        Camera camera = Minecraft.getInstance().gameRenderer.mainCamera;
        if (SableCompatClient.isOnSubLevel(mirror)) {
            return distanceLod(SableCompatClient.projectIntoSubLevel(mirror, camera.getPosition()), mirror.getBlockPos());
        }
        return distanceLod(LOD.at(camera, mirror.getBlockPos()));
    }

    public static int distanceLod(Vec3 eye, BlockPos mirrorPos) {
        double distSq = eye.distanceToSqr(Vec3.atCenterOf(mirrorPos));
        if (distSq <= 24 * 24) return 0;
        if (distSq <= 40 * 40) return 1;
        return 2;
    }

    private static String chainKey(UUID self, List<UUID> parentChain) {
        if (parentChain.isEmpty()) return self.toString();
        StringBuilder sb = new StringBuilder(parentChain.size() * 37 + 36);
        for (UUID u : parentChain) sb.append(u).append('_');
        sb.append(self);
        return sb.toString();
    }

    @Nullable
    public static MirrorReflectionTexture getMirrorTexture(UUID uuid, Vec2i screenSize, int lod) {
        int w = scaledResolution(screenSize.x(), 0, lod);
        int h = scaledResolution(screenSize.y(), 0, lod);
        // size is part of the id, so crossing a LOD band just resolves to a different cached texture
        ResourceLocation textureId = VistaMod.res(
                "mirror_" + uuid + "_" + w + "x" + h);
        return DynamicTextureRenderer.requestTexture(textureId, () ->
                new MirrorReflectionTexture(textureId, w, h, uuid, 0, List.of()));
    }

    @Nullable
    public static MirrorReflectionTexture getMirrorTextureForChain(UUID uuid, Vec2i screenSize,
                                                                    int depth, List<UUID> parentChain) {
        int w = scaledResolution(screenSize.x(), depth, 0);
        int h = scaledResolution(screenSize.y(), depth, 0);
        String name = "mirror_chain_" + chainKey(uuid, parentChain) + "_" + w + "x" + h + "_d" + depth;
        ResourceLocation textureId = VistaMod.res(name);
        final List<UUID> capturedChain = List.copyOf(parentChain);
        return DynamicTextureRenderer.requestTexture(textureId, () ->
                new MirrorReflectionTexture(textureId, w, h, uuid, depth, capturedChain));
    }
    @Nullable
    public static MirrorReflectionTexture getMirrorTexture(MirrorBlockEntity mirror, Vec2i screenSize, Vec3 eye, int lod) {
        MirrorReflectionTexture texture = getMirrorTexture(mirror.getId(), screenSize, lod);
        if (texture == null) return null;
        texture.requestReflection(mirror, eye);

        MirrorReflectionTexture shown = SHOWN_TEXTURES.get(mirror.getId());
        if (shown != null && shown != texture && !shown.isClosed()) {
            //lod just changed. the new one is empty or stale until it renders
            if (texture.isOlderThan(shown)) return shown;
            texture.takeOverFade(shown);
        }
        if (!texture.hasRenderedOnce()) return null;

        SHOWN_TEXTURES.put(mirror.getId(), texture);
        return texture;
    }

    @Nullable
    public static MirrorReflectionTexture getMirrorTextureForChain(MirrorBlockEntity mirror, Vec2i screenSize,
                                                                    Vec3 eye, int depth, List<UUID> parentChain) {
        MirrorReflectionTexture texture = getMirrorTextureForChain(mirror.getId(), screenSize, depth, parentChain);
        if (texture == null) return null;
        texture.requestReflection(mirror, eye);
        return texture.hasRenderedOnce() ? texture : null;
    }

    public static void onRenderTickEnd() {
        SCHEDULER.get().onEndOfFrame();
    }

    public static void clear() {
        SHOWN_TEXTURES.clear();
        resetScheduler();
    }
}
