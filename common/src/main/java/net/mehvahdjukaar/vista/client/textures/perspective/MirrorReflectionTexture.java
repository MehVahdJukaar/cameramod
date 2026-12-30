package net.mehvahdjukaar.vista.client.textures.perspective;

import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.api.VistaClientApi;
import net.mehvahdjukaar.vista.api.client.VistaPass;
import net.mehvahdjukaar.vista.client.MirrorReflection;
import net.mehvahdjukaar.vista.client.renderer.*;
import net.mehvahdjukaar.vista.common.mirror.MirrorBlock;
import net.mehvahdjukaar.vista.common.mirror.MirrorBlockEntity;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.List;
import java.util.UUID;

public class MirrorReflectionTexture extends PerspectiveTexture {

    private static final float MIN_NEAR = 0.05f;
    private static final double FRAME_BLOCKS = 2.0 / 16.0;
    private static final long FADE_DURATION_NANOS = 300_000_000L;

    private boolean hasRenderedOnce = false;
    private long firstRenderNanos = -1L;
    private long lastRenderNanos = -1L;
    @Nullable
    private Vec3 lastRenderedEye;
    @Nullable
    private Vec3 mirrorViewerEye;
    private final int recursionDepth;
    private final List<UUID> parentChain;

    public MirrorReflectionTexture(ResourceLocation resourceLocation, int width, int height, UUID id) {
        this(resourceLocation, width, height, id, 0, List.of());
    }

    public MirrorReflectionTexture(ResourceLocation resourceLocation, int width, int height,
                                   UUID id, int recursionDepth, List<UUID> parentChain) {
        super(resourceLocation, width, height, id);
        this.recursionDepth = recursionDepth;
        this.parentChain = List.copyOf(parentChain);
    }

    @Override
    public VistaPass.Kind getPassKind() {
        return VistaPass.Kind.MIRROR;
    }

    public int getRecursionDepth() {
        return recursionDepth;
    }

    public List<UUID> getParentChain() {
        return parentChain;
    }

    //null when player is one looking at it
    @Nullable
    public Vec3 getMirrorViewerEye() {
        return mirrorViewerEye;
    }

    public boolean hasRenderedOnce() {
        return hasRenderedOnce;
    }

    public boolean isOlderThan(MirrorReflectionTexture other) {
        return lastRenderNanos < other.lastRenderNanos;
    }

    //same mirror at another resolution. it was already visible so it shouldnt fade in again
    public void takeOverFade(MirrorReflectionTexture old) {
        firstRenderNanos = old.firstRenderNanos;
    }

    public float getFadeProgress() {
        if (firstRenderNanos < 0) return 0f;
        long elapsed = System.nanoTime() - firstRenderNanos;
        if (elapsed >= FADE_DURATION_NANOS) return 1f;
        if (elapsed <= 0) return 0f;
        return (float) ((double) elapsed / (double) FADE_DURATION_NANOS);
    }

    public void requestReflection(MirrorBlockEntity mirror, Vec3 eye) {
        var scheduler = MirrorTextureManager.SCHEDULER.get();
        if (!hasRenderedOnce) {
            scheduler.forceUpdateNextFrame(getTextureLocation());
        }

        Vec3 viewFindereye = VistaLevelRenderer.getCurrentViewFinderEye();
        boolean seenByOtherMod = VistaClientApi.isOtherModRenderingExtraView();
        //the reflection only depends from where the eye is, not where it look. so if it didnt move slow down
        Runnable render = () -> {
            if (isClosed()) return;
            boolean sameLevel = mirror.getLevel() == Minecraft.getInstance().level;
            if (sameLevel && !seenByOtherMod && hasRenderedOnce && recursionDepth == 0
                    && !isVisibleToPlayer(mirror)) return;
            mirrorViewerEye = viewFindereye;
            renderReflection(mirror, eye);
        };
        boolean eyeStandingStill = lastRenderedEye != null && lastRenderedEye.distanceToSqr(eye) < 1.0E-6;

        if (eyeStandingStill) {
            scheduler.requestUpdate(getTextureLocation(), ClientConfigs.MIRROR_IDLE_UPDATE_FPS.get(), render);
        } else {
            scheduler.requestUpdate(getTextureLocation(), render);
        }
    }

    private static boolean isVisibleToPlayer(MirrorBlockEntity mirror) {
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        AABB box = MirrorBlockEntityRenderer.getMirrorBounds(mirror);

        return !OcclusionChecker.isOccluded(mirror, box, mirror.getBlockState().getValue(MirrorBlock.FACING), pt);
    }

    public void renderReflection(MirrorBlockEntity mirror, Vec3 eye) {
        if (mirror.isRemoved()) return;
        Level level = mirror.getLevel();
        if (level == null) return;

        Direction dir = mirror.getBlockState().getValue(MirrorBlock.FACING);
        BlockPos pos = mirror.getBlockPos();
        double recession = MirrorBlock.surfaceRecession(mirror.getBlockState());
        Vec3 normal = Vec3.atLowerCornerOf(dir.getNormal());

        Vec3 worldUp = new Vec3(0, 1, 0);
        Vec3 camRight = normal.cross(worldUp).normalize();

        Vec2i connection = mirror.getConnectedCount();
        double halfW = (connection.x() - FRAME_BLOCKS) * 0.5;
        double halfH = (connection.y() - FRAME_BLOCKS) * 0.5;

        Vec3 masterCenter = Vec3.atCenterOf(pos).add(normal.scale(0.5 - recession));
        Vec3 groupCenter = masterCenter
                .add(camRight.scale((1-connection.x() ) * 0.5))
                .add(worldUp.scale((connection.y() - 1) * 0.5));

        MirrorReflection reflection = MirrorReflection.compute(groupCenter, normal, eye);
        if (!reflection.viewerInFront()) return;

        Vec3 halfRight = camRight.scale(halfW);
        Vec3 halfUp = worldUp.scale(halfH);
        Vec3 bottomLeft = groupCenter.subtract(halfRight).subtract(halfUp);
        Vec3 bottomRight = groupCenter.add(halfRight).subtract(halfUp);
        Vec3 topLeft = groupCenter.subtract(halfRight).add(halfUp);

        double depth = reflection.signedDistance();
        float near = Math.max(MIN_NEAR, (float) depth);

        Vec3 vbl = bottomLeft.subtract(reflection.reflectedEye());
        Vec3 vbr = bottomRight.subtract(reflection.reflectedEye());
        Vec3 vtl = topLeft.subtract(reflection.reflectedEye());

        float scale = near / (float) depth;
        float l = (float) vbl.dot(camRight) * scale;
        float r = (float) vbr.dot(camRight) * scale;
        float b = (float) vbl.dot(worldUp)  * scale;
        float t = (float) vtl.dot(worldUp)  * scale;

        int sceneRenderDistance = ClientConfigs.MIRROR_RENDER_DISTANCE.get();
        Integer renderDistanceOverride = null;
        if (recursionDepth > 0) {
            double divider = Math.pow(ClientConfigs.MIRROR_RECURSION_DIST_DIVIDER.get(), recursionDepth);
            renderDistanceOverride = (int) Math.max(1, sceneRenderDistance / divider);
            sceneRenderDistance = renderDistanceOverride;
        }

        //same 4x that GameRenderer.getDepthFar does. fog ends way before that anyways
        float far = near + sceneRenderDistance * 4f;
        Matrix4f projection = new Matrix4f().frustum(l, r, b, t, near, far);

        final float camYaw = dir.toYRot();
        SceneCameraSetup setup = (camera, pt) ->
                setupMirrorCamera(camera, level, reflection.reflectedEye(), camYaw);

        Vec3 bfsStart = groupCenter.add(normal.scale(1.0));

        boolean rendered = VistaLevelRenderer.render(this, mirror, setup, 0f, projection, bfsStart,
                renderDistanceOverride);
        if (!rendered) {
            return;
        }

        swapBackToFront();

        if (recursionDepth == 0) {
            ScreenDebugText.recordUpdate(getAssociatedUUID());
        }
        lastRenderedEye = eye;
        lastRenderNanos = System.nanoTime();
        if (!hasRenderedOnce) {
            hasRenderedOnce = true;
            firstRenderNanos = System.nanoTime();
        }
    }

    private void setupMirrorCamera(Camera camera, Level level, Vec3 reflectedEye, float yaw) {
        camera.initialized = true;
        camera.level = level;
        if (camera.entity == null) {
            camera.entity = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
        }

        Entity dummy = camera.getEntity();
        dummy.setPos(reflectedEye);
        dummy.setXRot(0f);
        dummy.setYRot(yaw);
        camera.setPosition(reflectedEye);
        camera.setRotation(yaw, 0f);

    }
}
