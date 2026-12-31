package net.mehvahdjukaar.vista.client.textures.perspective;

import net.mehvahdjukaar.moonlight.api.client.texture_renderer.DynamicTextureRenderer;
import net.mehvahdjukaar.moonlight.api.client.util.LOD;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.client.AdaptiveUpdateScheduler;
import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

public class MirrorTextureManager {

    private static final Map<UUID, OffAxisViewTexture<?>> SHOWN_TEXTURES = new HashMap<>();

    @Nullable
    private static AdaptiveUpdateScheduler<ResourceLocation> scheduler;

    public static final Supplier<AdaptiveUpdateScheduler<ResourceLocation>> SCHEDULER = () -> {
        if (scheduler == null) {
            scheduler = AdaptiveUpdateScheduler.builder()
                    .maxUpdatesPerSecond(ClientConfigs.MIRROR_MAX_UPDATE_FPS.get())
                    .minUpdatesPerSecond(ClientConfigs.MIRROR_MIN_UPDATE_FPS.get())
                    .budgetMsPerFrame(ClientConfigs.MIRROR_THROTTLING_UPDATE_MS.get())
                    .evictUnseenAfterSeconds(5)
                    .slowDownBelowFps(55)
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
        if (ViewFinderController.isZooming()) {
            return 0;
        }
        if (lod.within(24)) return 0;
        if (lod.within(40)) return 1;
        return 2;
    }

    public static int distanceLod(BlockEntity mirror) {
        Camera camera = Minecraft.getInstance().gameRenderer.mainCamera;
        return distanceLod(LOD.at(camera, mirror.getBlockPos()));
    }

    private static String chainKey(UUID self, List<UUID> parentChain) {
        if (parentChain.isEmpty()) return self.toString();
        StringBuilder sb = new StringBuilder(parentChain.size() * 37 + 36);
        for (UUID u : parentChain) sb.append(u).append('_');
        sb.append(self);
        return sb.toString();
    }

    @Nullable
    public static <T extends BlockEntity, V extends OffAxisViewTexture<T>> V resolveTexture(
            T mirror, UUID id, Vec2i screenSize, Vec3 eye, Factory<V> factory) {
        int depth = VistaLevelRenderer.getChildMirrorDepth();
        if (depth == 0) {
            return getMirrorTexture(mirror, id, screenSize, eye, distanceLod(LOD.at(mirror)), factory);
        }

        ClientConfigs.MirrorRecursionMode mode = ClientConfigs.MIRROR_RECURSION_MODE.get();
        switch (mode) {
            case OFF:
                return null;
            case SHARED: {
                int sharedLod = distanceLod(mirror);
                V shared = getMirrorTexture(id, screenSize, sharedLod, factory);
                if (shared != null && shared.hasRenderedOnce()) return shared;
                return getMirrorTexture(mirror, id, screenSize, eye, sharedLod, factory);
            }
            case RECURSIVE: {
                int maxDepth = ClientConfigs.MIRROR_MAX_RECURSION_DEPTH.get();
                if (depth > maxDepth) return null;
                List<UUID> chain = VistaLevelRenderer.getCurrentMirrorChain();
                return getMirrorTextureForChain(mirror, id, screenSize, eye, depth, chain, factory);
            }
            default:
                return null;
        }
    }

    @Nullable
    private static <V extends OffAxisViewTexture<?>> V getMirrorTexture(UUID uuid, Vec2i screenSize, int lod, Factory<V> factory) {
        int w = scaledResolution(screenSize.x(), 0, lod);
        int h = scaledResolution(screenSize.y(), 0, lod);
        // size is part of the id, so crossing a LOD band just resolves to a different cached texture
        ResourceLocation textureId = VistaMod.res(
                "mirror_" + uuid + "_" + w + "x" + h);
        return DynamicTextureRenderer.requestTexture(textureId, () ->
                factory.create(textureId, w, h, uuid, 0, List.of()));
    }

    @Nullable
    private static <T extends BlockEntity, V extends OffAxisViewTexture<T>> V getMirrorTexture(
            T mirror, UUID uuid, Vec2i screenSize, Vec3 eye, int lod, Factory<V> factory) {
        V texture = getMirrorTexture(uuid, screenSize, lod, factory);
        if (texture == null) return null;
        texture.requestReflection(mirror, eye);

        OffAxisViewTexture<?> shown = SHOWN_TEXTURES.get(uuid);
        if (shown != null && shown != texture && !shown.isClosed()) {
            //lod just changed. the new one is empty or stale until it renders
            if (texture.isOlderThan(shown)) return (V) shown;
            texture.takeOverFade(shown);
        }
        if (!texture.hasRenderedOnce()) return null;

        SHOWN_TEXTURES.put(uuid, texture);
        return texture;
    }

    @Nullable
    private static <T extends BlockEntity, V extends OffAxisViewTexture<T>> V getMirrorTextureForChain(
            T mirror, UUID uuid, Vec2i screenSize, Vec3 eye, int depth, List<UUID> parentChain, Factory<V> factory) {
        int w = scaledResolution(screenSize.x(), depth, 0);
        int h = scaledResolution(screenSize.y(), depth, 0);
        String name = "mirror_chain_" + chainKey(uuid, parentChain) + "_" + w + "x" + h + "_d" + depth;
        ResourceLocation textureId = VistaMod.res(name);
        final List<UUID> capturedChain = List.copyOf(parentChain);
        V texture = DynamicTextureRenderer.requestTexture(textureId, () ->
                factory.create(textureId, w, h, uuid, depth, capturedChain));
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

    public interface Factory<V> {
        V create(ResourceLocation id, int width, int height, UUID uuid, int recursionDepth, List<UUID> parentChain);
    }
}
