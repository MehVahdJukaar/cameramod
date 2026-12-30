package net.mehvahdjukaar.vista.client.renderer;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.mehvahdjukaar.moonlight.api.util.math.EntityAngles;
import net.mehvahdjukaar.moonlight.core.client.DummyCamera;
import net.mehvahdjukaar.vista.api.VistaClientApi;
import net.mehvahdjukaar.vista.api.client.ViewFinderLens;
import net.mehvahdjukaar.vista.api.client.VistaPass;
import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.mehvahdjukaar.vista.client.VistaClientPlatStuff;
import net.mehvahdjukaar.vista.client.textures.perspective.MirrorReflectionTexture;
import net.mehvahdjukaar.vista.client.textures.perspective.PerspectiveTexture;
import net.mehvahdjukaar.vista.common.mirror.MirrorBlockEntity;
import net.mehvahdjukaar.vista.common.view_finder.ViewFinderBlockEntity;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.mehvahdjukaar.vista.integration.CompatHandler;
import net.mehvahdjukaar.vista.integration.iris.IrisCompat;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11C;

import java.util.*;

import static net.minecraft.client.Minecraft.ON_OSX;

public class VistaLevelRenderer {

    private static final Deque<RenderFrame> RENDER_STACK = new ArrayDeque<>();
    private static final List<DummyCamera> DUMMY_CAMERA_POOL = new ArrayList<>();
    private static final Map<SectionOcclusionGraph, Vec3> LAST_OFF_AXIS_EYE = new WeakHashMap<>();
    //lazy
    private static DummyCamera viewFinderViewer = null;

    private static ResourceKey<Level> lastLevel = null;
    private static Vec3 mainBobEyeOffset = Vec3.ZERO;

    public static boolean isRenderingVistaPass() {
        return !RENDER_STACK.isEmpty();
    }

    public static boolean isRenderingExtraView() {
        return isRenderingVistaPass() || VistaClientApi.isOtherModRenderingExtraView();
    }

    public static boolean isRenderingShadows() {
        if (CompatHandler.IRIS && IrisCompat.isRenderingShadowPass()) return true;
        return ProjectorShadowMapRenderer.isRenderingShadowmap();
    }

    public static boolean isRenderingMirrorReflection() {
        RenderFrame top = RENDER_STACK.peek();
        return top != null && top.isMirror();
    }

    public static boolean isRenderingCameraFeed() {
        RenderFrame top = RENDER_STACK.peek();
        return top != null && top.pass.isFeed();
    }

    public static ViewFinderLens getActiveLens() {
        RenderFrame top = RENDER_STACK.peek();
        if (top != null) return top.pass.lens();
        ViewFinderBlockEntity vf = ViewFinderController.getViewFinder();
        if (vf == null) {
            return ViewFinderLens.DEFAULT;
        } else {
            return VistaClientApi.getLensFor(vf.getDisplayedItem());
        }
    }

    @Nullable
    public static PerspectiveTexture getCurrentTexture() {
        RenderFrame top = RENDER_STACK.peek();
        return top == null ? null : top.texture;
    }

    @Nullable
    public static VistaPass getCurrentPass() {
        RenderFrame top = RENDER_STACK.peek();
        return top == null ? null : top.pass;
    }


    public static boolean skipsModRenderEvents() {
        return (isRenderingVistaPass() && ClientConfigs.SKIP_MOD_RENDER_EVENTS.get());
    }

    public static boolean skipsParticles() {
        return isRenderingVistaPass() && ClientConfigs.SKIP_PARTICLES.get();
    }

    public static boolean skipsTranslucencySorting() {
        return isRenderingVistaPass() && ClientConfigs.SKIP_TRANSLUCENCY_SORTING.get();
    }


    //a mirror seen from the player camera
    public static boolean isRenderingMirrorOfMainView() {
        if (VistaClientApi.isOtherModRenderingExtraView()) return false;
        RenderFrame top = RENDER_STACK.peek();
        return top != null && top.isMirror() && top.mirrorViewerEye == null;
    }

    @Nullable
    public static Vec3 getCurrentViewFinderEye() {
        RenderFrame top = RENDER_STACK.peek();
        if (top == null) return null;
        if (top.isMirror()) return top.mirrorViewerEye;
        return Minecraft.getInstance().gameRenderer.mainCamera.getPosition();
    }

    @Nullable
    public static Camera getMirrorViewer() {
        RenderFrame top = RENDER_STACK.peek();
        return top == null ? null : top.mirrorViewer;
    }


    public static boolean needsManualSurfaceOffset() {
        if (isRenderingVistaPass()) return true;
        return Minecraft.getInstance().options.graphicsMode().get() == GraphicsStatus.FAST;
    }

    public static void captureMainBobEyeOffset(Camera camera, Matrix4f bobPose) {
        Vector3f off = new Matrix4f(bobPose).invert().getTranslation(new Vector3f());
        camera.rotation().transform(off);
        mainBobEyeOffset = new Vec3(off.x, off.y, off.z);
    }

    public static Vec3 getMainBobEyeOffset() {
        return mainBobEyeOffset;
    }

    public static boolean isViewFinderRenderingLiveFeed(ViewFinderBlockEntity vf) {
        for (RenderFrame f : RENDER_STACK) {
            if (f.owner() == vf) return true;
        }
        return false;
    }

    public static boolean isFeedOnRenderStack(UUID broadcastUuid) {
        for (RenderFrame f : RENDER_STACK) {
            if (f.owner() instanceof ViewFinderBlockEntity vf && broadcastUuid.equals(vf.getBroadcastUUID())) {
                return true;
            }
        }
        return false;
    }

    public static int getChildMirrorDepth() {
        RenderFrame top = RENDER_STACK.peek();
        if (top == null) return 0;
        if (top.texture instanceof MirrorReflectionTexture m) return m.getRecursionDepth() + 1;
        return 1;
    }

    public static List<UUID> getCurrentMirrorChain() {
        RenderFrame top = RENDER_STACK.peek();
        if (top == null || !(top.texture instanceof MirrorReflectionTexture m)) return List.of();
        List<UUID> parents = m.getParentChain();
        List<UUID> chain = new ArrayList<>(parents.size() + 1);
        chain.addAll(parents);
        chain.add(((MirrorBlockEntity) top.owner()).getId());
        return chain;
    }

    public static void clear() {
        DUMMY_CAMERA_POOL.clear();
        viewFinderViewer = null;
        LAST_OFF_AXIS_EYE.clear();
        LevelRendererFrustumState.clearManaged();
        RENDER_STACK.clear();
    }


    public static DummyCamera getDummyCamera() {
        return acquireDummyCamera(0);
    }

    private static DummyCamera acquireDummyCamera(int depth) {
        while (DUMMY_CAMERA_POOL.size() <= depth) {
            DUMMY_CAMERA_POOL.add(new DummyCamera());
        }
        return DUMMY_CAMERA_POOL.get(depth);
    }

    public static boolean render(PerspectiveTexture text, ViewFinderBlockEntity tile) {
        return render(text, tile, (camera, partialTicks) -> setupSceneCamera(tile, camera, partialTicks),
                tile.getFOV(), null, null, null);
    }

    /**
     * @param fov                    ignored when customProjection is given
     * @param customProjection       used as-is instead of a symmetric perspective. Mirrors pass an
     *                               off-axis frustum shaped to their frame, so the near plane is the
     *                               mirror itself
     * @param cameraBfsPosOverride       world position the camera is moved to just for the occlusion BFS.
     *                               Mirrors on walls need it: the reflected eye sits inside the wall
     *                               block, so smart culling would propagate "blocked" everywhere
     * @param renderDistanceOverride per-pass chunk render distance, used to attenuate mirror nesting
     * @return false if the pass got skipped and the canvas wasnt touched
     */
    public static boolean render(PerspectiveTexture text, BlockEntity owner,
                              SceneCameraSetup cameraSetup, float fov,
                              @Nullable Matrix4f customProjection,
                              @Nullable Vec3 cameraBfsPosOverride,
                              @Nullable Integer renderDistanceOverride) {
        Minecraft mc = Minecraft.getInstance();

        if (mc.level == null) return false;
        //debounce dimension changing for some reason idk yet
        if (mc.level.dimension() != lastLevel) {
            lastLevel = mc.level.dimension();
            return false;
        }

        //mirrors keep the lens of whatever view they are seen from
        ViewFinderLens lens = owner instanceof ViewFinderBlockEntity vf ?
                VistaClientApi.getLensFor(vf.getDisplayedItem()) : getActiveLens();
        VistaPass pass = new VistaPass(text.getAssociatedUUID(), text.getRenderTarget(), owner, owner.getLevel(),
                RENDER_STACK.size(), text.getPassKind(), lens);

        boolean[] rendered = {false};
        Runnable task = () -> rendered[0] = doRender(mc, pass, text, cameraSetup, fov,
                customProjection, cameraBfsPosOverride, renderDistanceOverride);

        for (var r : VistaClientApi.getExtraViewRenderers()) {
            Runnable inner = task;
            task = () -> r.wrapPassRenderer(pass, inner);
        }

        task.run();
        return rendered[0];
    }

    private static boolean doRender(Minecraft mc, VistaPass pass, PerspectiveTexture text,
                                    SceneCameraSetup cameraSetup, float fov,
                                    @Nullable Matrix4f customProjection,
                                    @Nullable Vec3 cameraBfsPosOverride,
                                    @Nullable Integer renderDistanceOverride) {
        //    if (pass.owner().getLevel() != mc.level) return false;
        if (pass.level() != mc.level) return false;
        int depth = pass.stackDepth();
        boolean isOutermost = depth == 0;

        GameRendererState oldGameState = GameRendererState.capture(mc);

        Camera mainCamera = oldGameState.mainCamera();
        RenderTarget canvas = text.getRenderTarget();
        mc.mainRenderTarget = canvas;

        if (CompatHandler.IRIS) {
            IrisCompat.onFeedCanvasBound(canvas);
        }

        Camera camera = acquireDummyCamera(depth);
        mc.gameRenderer.mainCamera = camera;

        // switch to feed camera state
        LevelRendererFrustumState oldCameraState = LevelRendererFrustumState.capture(mc.levelRenderer);
        LevelRendererFrustumState feedCameraState = text.getRendererState();

        RenderSystemState oldRenderState = RenderSystemState.capture();

        FabulousDeferredState fabulousState = FabulousDeferredState.captureAndDisable(mc.levelRenderer);

        Vec3 mirrorViewerEye = null;
        Camera mirrorViewer = null;
        if (text instanceof MirrorReflectionTexture mrt) {
            mirrorViewerEye = mrt.getMirrorViewerEye();
            mirrorViewer = mirrorViewerEye == null ? mainCamera : placeViewFinderViewer(mc.level, mirrorViewerEye);
        }
        RENDER_STACK.push(new RenderFrame(
                text, pass, customProjection != null, cameraBfsPosOverride,
                mirrorViewerEye, mirrorViewer));

        CameraType oldCameraType = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);

        try {
            float partialTicks = mc.getTimer().getGameTimeDeltaPartialTick(true);
            cameraSetup.setup(camera, partialTicks);

            canvas.bindWrite(true);
            RenderSystem.viewport(0, 0, canvas.width, canvas.height);

            text.applyPostChain();

            int requestedDist = renderDistanceOverride != null
                    ? renderDistanceOverride
                    : calculateRenderDistance(fov);
            mc.gameRenderer.renderDistance = Math.min(oldGameState.renderDistance(), requestedDist);
            RenderSystem.clear(16640, ON_OSX);
            FogRenderer.setupNoFog();
            RenderSystem.enableCull();

            feedCameraState.apply(mc.levelRenderer);

            if (isOutermost) {
                LevelRendererFrustumState.setMainGraph(oldCameraState.getOcclusionGraph());
            }

            renderLevel(mc, canvas, camera, fov, customProjection);

            feedCameraState.copyFrom(mc.levelRenderer);

            if (mc.gameRenderer.postEffect != null && mc.gameRenderer.effectActive) {
                RenderSystem.disableBlend();
                RenderSystem.disableDepthTest();
                RenderSystem.resetTextureMatrix();
                DeltaTracker deltaTracker = mc.getTimer();
                mc.gameRenderer.postEffect.process(deltaTracker.getGameTimeDeltaTicks());
            }
        } finally {
            if (isOutermost) {
                LevelRendererFrustumState.setMainGraph(null);
            }

            mc.options.setCameraType(oldCameraType);

            fabulousState.restore(mc.levelRenderer);
            oldCameraState.apply(mc.levelRenderer);
            oldRenderState.apply();
            // clear depth only; clearing color here causes visible world/water popping
            RenderSystem.clear(GL11C.GL_DEPTH_BUFFER_BIT, ON_OSX);

            RENDER_STACK.pop();
            oldGameState.restore(mc);

            if (!isOutermost) {
                RenderTarget m = oldGameState.mainTarget();
                m.bindWrite(true);
                RenderSystem.viewport(0, 0, m.width, m.height);
            }
        }
        return true;
    }

    private static Integer calculateRenderDistance(float fov) {
        //TODO: improve
        return ClientConfigs.RENDER_DISTANCE.get();
    }


    //same as game renderer render level but simplified
    private static void renderLevel(Minecraft mc, RenderTarget target, Camera camera, float fov,
                                    @Nullable Matrix4f customProjection) {
        DeltaTracker deltaTracker = mc.getTimer();
        GameRenderer gr = mc.gameRenderer;
        LevelRenderer lr = mc.levelRenderer;
        Matrix4f oldProjectionMatrix = new Matrix4f(RenderSystem.getProjectionMatrix());

        Matrix4f projMatrix = customProjection != null
                ? new Matrix4f(customProjection)
                : createProjectionMatrixForCamera(gr, target, fov);

        PoseStack poseStack = new PoseStack();

        // Don't bake bobView/bobHurt in here
        Quaternionf cameraRotation = camera.rotation().conjugate(new Quaternionf());
        Matrix4f cameraMatrix = (new Matrix4f()).rotation(cameraRotation);
        Vec3 cameraPos = camera.getPosition();

        Matrix4f cullMatrix = projMatrix;
        if (customProjection != null && CompatHandler.SODIUM) {
            //sodium searches sections from the eye and never gets past a near plane this far. move it back, sides stay the same
            float near = ViewFinderBlockEntity.NEAR_PLANE;
            float far = projMatrix.perspectiveFar();
            //standard prespective stuff
            cullMatrix = new Matrix4f(projMatrix)
                    .m22((far + near) / (near - far))
                    .m32(2 * far * near / (near - far));
        }

        gr.resetProjectionMatrix(projMatrix);
        lr.prepareCullFrustum(cameraPos, cameraMatrix, cullMatrix);

        boolean irisWasRenderingLevel = CompatHandler.IRIS && IrisCompat.isIrisRenderingLevel();
        VistaPass pass = RENDER_STACK.peek().pass;
        Runnable draw = () -> lr.renderLevel(deltaTracker, false, camera, gr,
                gr.lightTexture(), cameraMatrix, projMatrix);
        for (var r : VistaClientApi.getExtraViewRenderers()) {
            Runnable inner = draw;
            draw = () -> r.wrapLevelRenderer(pass, camera, cameraMatrix, projMatrix, inner);
        }
        try {
            draw.run();
        } finally {
            if (irisWasRenderingLevel) IrisCompat.setIrisRenderingLevel(true);
        }

        Matrix4f modelViewMatrix = RenderSystem.getModelViewMatrix();

        VistaClientPlatStuff.dispatchRenderStageAfterLevel(mc, poseStack, camera, modelViewMatrix, projMatrix);
        gr.resetProjectionMatrix(oldProjectionMatrix);
    }

    @SuppressWarnings("ConstantConditions")
    private static void setupSceneCamera(ViewFinderBlockEntity tile, Camera camera, float partialTicks) {
        Level level = tile.getLevel();
        Quaternionf viewFinderRot = tile.getWorldOrientation(partialTicks);
        EntityAngles entityAngles = EntityAngles.fromQuaternion(viewFinderRot);
        float yaw = entityAngles.yaw();
        float pitch = entityAngles.pitch();

        camera.initialized = true;
        camera.level = level;
        if (camera.entity == null) {
            camera.entity = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
        }
        Entity dummyCameraEntity = camera.getEntity();
        Vec3 pos = tile.getCameraEyePos(partialTicks);
        dummyCameraEntity.setPos(pos);
        dummyCameraEntity.setXRot(pitch);
        dummyCameraEntity.setYRot(yaw + 180);

        camera.setPosition(pos);
        camera.setRotation(yaw, pitch);
        // yaw/pitch lose roll (sublevels)
        Quaternionf cameraRot = camera.rotation().set(viewFinderRot).rotateY(Mth.PI);
        camera.getLookVector().set(0, 0, -1).rotate(cameraRot);
        camera.getUpVector().set(0, 1, 0).rotate(cameraRot);
        camera.getLeftVector().set(-1, 0, 0).rotate(cameraRot);
    }

    private static Camera placeViewFinderViewer(Level level, Vec3 eye) {
        if (viewFinderViewer == null) {
            viewFinderViewer = new DummyCamera();
        }
        Camera camera = viewFinderViewer;

        camera.initialized = true;
        camera.level = level;
        if (camera.entity == null || camera.entity.level() != level) {
            camera.entity = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
        }
        camera.entity.setPos(eye);
        camera.setPosition(eye);
        return camera;
    }

    //Same as GameRenderer getProjectionMatrix but with custom fov and aspect ratio based on target size, and no zoom support (for now)
    private static Matrix4f createProjectionMatrixForCamera(GameRenderer gr, RenderTarget target, float fov) {
        Matrix4f matrix4f = new Matrix4f();
        float zoom = 1;

        if (zoom != 1.0F) {
            float zoomX = 0;
            float zoomY = 0;
            matrix4f.translate(zoomX, -zoomY, 0.0F);
            matrix4f.scale(zoom, zoom, 1.0F);
        }
        float depthFar = gr.getDepthFar();

        return matrix4f.perspective(fov * Mth.DEG_TO_RAD,
                (float) target.width / (float) target.height,
                ViewFinderBlockEntity.NEAR_PLANE, depthFar);
    }


    //mixin called stuff

    public static boolean onSetupRenderer(LevelRenderer lr, Camera camera, Frustum frustum, boolean hasCapturedFrustum, boolean isSpectator) {
        if (!isRenderingVistaPass()) {
            return false;
        }

        if (CompatHandler.SODIUM) return false;

        Vec3 cameraPosition = camera.getPosition();
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel clientLevel = minecraft.level;

        //TODO: change
        if (minecraft.options.getEffectiveRenderDistance() != lr.lastViewDistance) {
            viewAreaStuffChanged(lr); //this initializes stuff and is crucial but could be hooked up better
        }

        clientLevel.getProfiler().push("camera");

        SectionOcclusionGraph graph = lr.sectionOcclusionGraph;

        Entity cameraEntity = camera.entity;
        double playerX = cameraEntity.getX();
        double playerY = cameraEntity.getY();
        double playerZ = cameraEntity.getZ();

        int cameraSectionX = SectionPos.posToSectionCoord(playerX);
        int cameraSectionY = SectionPos.posToSectionCoord(playerY);
        int cameraSectionZ = SectionPos.posToSectionCoord(playerZ);

        if (lr.lastCameraSectionX != cameraSectionX ||
                lr.lastCameraSectionY != cameraSectionY ||
                lr.lastCameraSectionZ != cameraSectionZ) {

            lr.lastCameraSectionX = cameraSectionX;
            lr.lastCameraSectionY = cameraSectionY;
            lr.lastCameraSectionZ = cameraSectionZ;

            //lr.viewArea.repositionCamera(cameraX, cameraZ);
        }

        lr.sectionRenderDispatcher.setCamera(cameraPosition);

        clientLevel.getProfiler().popPush("cull");
        minecraft.getProfiler().popPush("culling");

        BlockPos cameraBlockPos = camera.getBlockPosition();

        double cameraUnitX = Math.floor(cameraPosition.x / 8.0);
        double cameraUnitY = Math.floor(cameraPosition.y / 8.0);
        double cameraUnitZ = Math.floor(cameraPosition.z / 8.0);

        if (cameraUnitX != lr.prevCamX ||
                cameraUnitY != lr.prevCamY ||
                cameraUnitZ != lr.prevCamZ) {
            graph.invalidate();
        }

        lr.prevCamX = cameraUnitX;
        lr.prevCamY = cameraUnitY;
        lr.prevCamZ = cameraUnitZ;

        minecraft.getProfiler().popPush("update");

        if (!hasCapturedFrustum) {
            boolean smartCulling = minecraft.smartCull;

            // vanilla disables smart culling for spectators inside solid blocks
            if (isSpectator && clientLevel.getBlockState(cameraBlockPos).isSolidRender(clientLevel, cameraBlockPos)) {
                //    smartCulling = false;
            }

            double entityViewScale = Mth.clamp( //TODO: change these
                    (double) minecraft.options.getEffectiveRenderDistance() / 8.0, 1.0, 2.5
            ) * minecraft.options.entityDistanceScaling().get();
            Entity.setViewScale(entityViewScale);

            minecraft.getProfiler().push("section_occlusion_graph");

            RenderFrame currentFrame = RENDER_STACK.peek();
            Vec3 bfsOverride = currentFrame != null ? currentFrame.cameraBfsPosOverride : null;
            Vec3 actualCamPos = null;
            if (bfsOverride != null) {
                actualCamPos = camera.getPosition();
                camera.setPosition(bfsOverride);
            }
            try {
                graph.update(smartCulling, camera, frustum, lr.visibleSections);
            } finally {
                if (actualCamPos != null) camera.setPosition(actualCamPos);
            }

            minecraft.getProfiler().pop();

            double cameraRotXHalf = Math.floor(camera.getXRot() / 2.0);
            double cameraRotYHalf = Math.floor(camera.getYRot() / 2.0);

            boolean hasOffAxis = currentFrame != null && currentFrame.hasOffAxisFrustum
                    && offAxisEyeMoved(graph, camera.getPosition());
            if (graph.consumeFrustumUpdate() ||
                    cameraRotXHalf != lr.prevCamRotX ||
                    cameraRotYHalf != lr.prevCamRotY ||
                    hasOffAxis) {

                lr.applyFrustum(LevelRenderer.offsetFrustum(frustum));
                lr.prevCamRotX = cameraRotXHalf;
                lr.prevCamRotY = cameraRotYHalf;
            }
        }

        minecraft.getProfiler().pop();

        return true;
    }

    private static boolean offAxisEyeMoved(SectionOcclusionGraph graph, Vec3 eye) {
        Vec3 lastEye = LAST_OFF_AXIS_EYE.get(graph);
        if (lastEye != null && lastEye.distanceToSqr(eye) < 1.0E-8) {
            return false;
        }
        LAST_OFF_AXIS_EYE.put(graph, eye);
        return true;
    }

    private static void viewAreaStuffChanged(LevelRenderer lr) {
        Level level = Minecraft.getInstance().level;
        Minecraft mc = Minecraft.getInstance();

        lr.lastViewDistance = mc.options.getEffectiveRenderDistance();
        if (lr.viewArea != null) {
            //    lr.viewArea.releaseAllBuffers();
        }

        //    lr.sectionRenderDispatcher.blockUntilClear();

        //lr.viewArea = new ViewArea(lr.sectionRenderDispatcher, level, mc.options.getEffectiveRenderDistance(), lr);
        lr.sectionOcclusionGraph.waitAndReset(lr.viewArea);
        lr.visibleSections.clear();
        Entity entity = mc.getCameraEntity();
        if (entity != null) {
            lr.viewArea.repositionCamera(entity.getX(), entity.getZ());
        }

    }

    private record RenderFrame(
            PerspectiveTexture texture,
            VistaPass pass,
            boolean hasOffAxisFrustum,
            @Nullable Vec3 cameraBfsPosOverride,
            @Nullable Vec3 mirrorViewerEye,
            @Nullable Camera mirrorViewer
    ) {
        private Object owner() {
            return pass.viewOwner();
        }

        private boolean isMirror() {
            return pass.isMirror();
        }
    }
}
