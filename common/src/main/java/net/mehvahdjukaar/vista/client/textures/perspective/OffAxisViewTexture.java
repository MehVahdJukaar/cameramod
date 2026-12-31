package net.mehvahdjukaar.vista.client.textures.perspective;

import net.mehvahdjukaar.vista.api.VistaClientApi;
import net.mehvahdjukaar.vista.client.renderer.*;
import net.mehvahdjukaar.vista.common.mirror.MirrorBlock;
import net.mehvahdjukaar.vista.common.mirror.MirrorBlockEntity;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.List;
import java.util.UUID;

public abstract class OffAxisViewTexture<T extends BlockEntity> extends PerspectiveTexture {

    private static final float MIN_NEAR = 0.05f;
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

    protected OffAxisViewTexture(ResourceLocation resourceLocation, int width, int height,
                                   UUID id, int recursionDepth, List<UUID> parentChain) {
        super(resourceLocation, width, height, id);
        this.recursionDepth = recursionDepth;
        this.parentChain = List.copyOf(parentChain);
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

    public boolean isOlderThan(OffAxisViewTexture<?> other) {
        return lastRenderNanos < other.lastRenderNanos;
    }

    //same mirror at another resolution. it was already visible so it shouldnt fade in again
    public void takeOverFade(OffAxisViewTexture<?> old) {
        firstRenderNanos = old.firstRenderNanos;
    }

    public float getFadeProgress() {
        if (firstRenderNanos < 0) return 0f;
        long elapsed = System.nanoTime() - firstRenderNanos;
        if (elapsed >= FADE_DURATION_NANOS) return 1f;
        if (elapsed <= 0) return 0f;
        return (float) ((double) elapsed / (double) FADE_DURATION_NANOS);
    }

    @Nullable
    protected abstract OffAxisViewTexture.ViewPlane getViewPlane(T mirror, Vec3 eye);

    @Nullable
    protected Integer getRenderDistanceOverride() {
        if (recursionDepth == 0) return null;
        double divider = Math.pow(ClientConfigs.MIRROR_RECURSION_DIST_DIVIDER.get(), recursionDepth);
        return (int) Math.max(1, ClientConfigs.MIRROR_RENDER_DISTANCE.get() / divider);
    }

    public void requestReflection(T mirror, Vec3 eye) {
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
                    && !isVisibleToPlayer((MirrorBlockEntity) mirror)) return;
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

    public void renderReflection(T mirror, Vec3 eye) {
        if (mirror.isRemoved()) return;
        Level level = mirror.getLevel();
        if (level == null) return;

        ViewPlane vp = getViewPlane(mirror, eye);
        if (vp == null) return;

        Vec3 normal = vp.normal();
        Vec3 reflectedEye = vp.reflectedEye();

        Vec3 worldUp = new Vec3(0, 1, 0);
        Vec3 camRight = normal.cross(worldUp).normalize();

        Vec3 groupCenter = vp.center();
        Vec3 halfRight = camRight.scale(vp.halfW());
        Vec3 halfUp = worldUp.scale(vp.halfH());
        Vec3 bottomLeft = groupCenter.subtract(halfRight).subtract(halfUp);
        Vec3 bottomRight = groupCenter.add(halfRight).subtract(halfUp);
        Vec3 topLeft = groupCenter.subtract(halfRight).add(halfUp);

        double depth = groupCenter.subtract(reflectedEye).dot(normal);
        if (depth <= 0) {
            return;
        }
        float near = Math.max(MIN_NEAR, (float) depth);

        Vec3 vbl = bottomLeft.subtract(reflectedEye);
        Vec3 vbr = bottomRight.subtract(reflectedEye);
        Vec3 vtl = topLeft.subtract(reflectedEye);

        float scale = near / (float) depth;
        float l = (float) vbl.dot(camRight) * scale;
        float r = (float) vbr.dot(camRight) * scale;
        float b = (float) vbl.dot(worldUp)  * scale;
        float t = (float) vtl.dot(worldUp)  * scale;

        Integer renderDistanceOverride = getRenderDistanceOverride();
        int sceneRenderDistance = renderDistanceOverride != null ? renderDistanceOverride : ClientConfigs.MIRROR_RENDER_DISTANCE.get();

        //same 4x that GameRenderer.getDepthFar does. fog ends way before that anyways
        float far = near + sceneRenderDistance * 4f;
        Matrix4f projection = new Matrix4f().frustum(l, r, b, t, near, far);

        final float camYaw = (float) Math.toDegrees(Math.atan2(-normal.x, normal.z));
        SceneCameraSetup setup = (camera, pt) ->
                setupMirrorCamera(camera, level, reflectedEye, camYaw);

        boolean rendered = VistaLevelRenderer.render(this, mirror, setup, 0f, projection, vp.bfsStart(),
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
        VistaLevelRenderer.initDummyCamera(camera, level);

        Entity dummy = camera.getEntity();
        dummy.setPos(reflectedEye);
        dummy.setXRot(0f);
        dummy.setYRot(yaw);
        camera.setPosition(reflectedEye);
        camera.setRotation(yaw, 0f);
    }

    public record ViewPlane(Vec3 center, double halfW, double halfH, Vec3 normal,
                            Vec3 reflectedEye, Vec3 bfsStart) {
    }
}
