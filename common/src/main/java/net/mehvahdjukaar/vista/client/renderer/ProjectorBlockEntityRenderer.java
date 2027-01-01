package net.mehvahdjukaar.vista.client.renderer;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.candlelight.api.VirtualOverride;
import net.mehvahdjukaar.moonlight.api.client.util.LOD;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.VistaModClient;
import net.mehvahdjukaar.vista.api.client.ScreenFit;
import net.mehvahdjukaar.vista.api.client.TvScreenContext;
import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.mehvahdjukaar.vista.client.VistaRenderTypes;
import net.mehvahdjukaar.vista.client.textures.TvScreenVertexConsumers;
import net.mehvahdjukaar.vista.common.projector.ProjectorBlockEntity;
import net.mehvahdjukaar.vista.common.projector.PyramidGeometry;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.mehvahdjukaar.vista.integration.CompatHandler;
import net.mehvahdjukaar.vista.integration.iris.IrisCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.lwjgl.opengl.GL30C;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;


public class ProjectorBlockEntityRenderer implements BlockEntityRenderer<ProjectorBlockEntity> {
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new ByteBufferBuilder(1536));
    private static final Deque<List<ProjectorBlockEntity>> QUEUES = new ArrayDeque<>();


    private static RenderTarget wallColorCopy;

    public ProjectorBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return ClientConfigs.PROJECTOR_RENDER_DISTANCE.get();
    }

    @Override
    public boolean shouldRenderOffScreen(ProjectorBlockEntity blockEntity) {
        return true;
    }

    //TODO: fabric
    @VirtualOverride("neoforge")
    public AABB getRenderBoundingBox(ProjectorBlockEntity tile) {
        PyramidGeometry p = tile.getProjection();
        AABB box = new AABB(tile.getBlockPos());

        if (p == null) {
            return box;
        }
        return box.minmax(p.getContainingBoundingBox());
    }

    @Override
    public void render(ProjectorBlockEntity tile, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                       int light, int overlay) {
        if (CompatHandler.IRIS && (IrisCompat.isRenderingShadowPass())) {
            return;
        }

        PyramidGeometry p = tile.getProjection();
        if (p != null) {
            if (!Minecraft.getInstance().levelRenderer.cullingFrustum.isVisible(p.getContainingBoundingBox())) {
                return;
            }
            //A shaderpack replaced our shader and we cant project with theirs
            if (VistaModClient.PROJECTOR_SHADER.get() == GameRenderer.getRendertypeEntityTranslucentEmissiveShader()) {
                return;
            }
            LOD lod = ViewFinderController.ignoreDistanceIfZooming(LOD.at(tile));
            float length = p.getFocusedPictureSize().lengthSquared();
            if (length <= 1 && !lod.isMedium()) {
                return;
            }
            if (length <= 4 && !lod.isFar()) {
                return;
            }
            if (!QUEUES.isEmpty()) {
                QUEUES.peek().add(tile);
            }
            if (!ClientConfigs.PROJECTOR_FANCY_BEAM.get()) {
                renderBeamFrustum(p, tile.getBlockPos(), poseStack, buffer);
            }
        }
    }

    private static void renderBeamFrustum(PyramidGeometry p, BlockPos pos, PoseStack poseStack, MultiBufferSource buffer) {
        Vec3 blockOrigin = Vec3.atLowerCornerOf(pos);
        Vec3[] near = p.cornersAround(p.origin.subtract(blockOrigin), 0.1875, 0.1875);
        Vec3[] far = p.getFarCorners();
        float t = Math.min(1, Math.min(3.75f, p.getCenterDepth() * 0.25f) / p.maxDepth);
        Vec3[] end = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            end[i] = near[i].lerp(far[i].subtract(blockOrigin), t);
        }
        renderLightFrustum(near, end, 0xFFF3DD, ClientConfigs.PROJECTOR_BEAM_STRENGTH.get(), poseStack, buffer);
    }

    public static void renderLightFrustum(Vec3[] near, Vec3[] end, int color, float strength,
                                          PoseStack poseStack, MultiBufferSource buffer) {
        int s = (int) (strength * 255);
        int startColor = FastColor.ARGB32.color(s, color);
        int endColor = FastColor.ARGB32.color(0, color);
        VertexConsumer vc = buffer.getBuffer(VistaRenderTypes.PROJECTOR_BEAM);
        Matrix4f mat = poseStack.last().pose();
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            beamVertex(vc, mat, near[i], startColor);
            beamVertex(vc, mat, near[j], startColor);
            beamVertex(vc, mat, end[j], endColor);
            beamVertex(vc, mat, end[i], endColor);
        }
    }

    private static void beamVertex(VertexConsumer vc, Matrix4f mat, Vec3 v, int color) {
        vc.addVertex(mat, (float) v.x, (float) v.y, (float) v.z)
                .setColor(color);
    }

    public static void onLevelRenderStart() {
        QUEUES.push(new ArrayList<>());
    }


    public static void endLevelPass() {
        QUEUES.pop();
    }

    public static void renderQueued(Vec3 cameraPos, Matrix4f cameraRotation) {
        var queue = QUEUES.peek();
        if (queue == null || queue.isEmpty()) {
            return;
        }

        //taken before any projector draws, so they dont see each other light
        copyBackgroundColor();

        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.set(cameraRotation);
        RenderSystem.applyModelViewMatrix();

        //watch out for reentrancy here. Only interate on a copy of a list as more could be added within
        var finalList = new ArrayList<>(queue);
        for (ProjectorBlockEntity tile : finalList) {
            PyramidGeometry p = tile.getProjection();
            if (p == null) {
                continue;
            }

            Level level = tile.getLevel();
            if (p.isStale()) {
                p = tile.rebuildProjection();
            }
            float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            List<Entity> entities = level.getEntities((Entity) null, p.getContainingBoundingBox(), e -> !e.isSpectator() && !e.isInvisible());
            int shadowTile = ProjectorShadowMapRenderer.render(p, level, entities, partialTick);

            ShaderInstance shader = VistaModClient.PROJECTOR_SHADER.get();
            Vec3 lens = p.origin.subtract(cameraPos);
            setVec3(shader, "CameraToProjectorLens", lens);
            Matrix4f cameraRelativeToLensClip = p.getLensRelativeToLensClip()
                    .translate((float) -lens.x, (float) -lens.y, (float) -lens.z);
            shader.safeGetUniform("CameraRelativeToLensClip").set(cameraRelativeToLensClip);
            shader.safeGetUniform("LensTanHalfFov").set(p.tanHalfFov * p.aspectRatio, p.tanHalfFov);
            shader.safeGetUniform("LensNear").set(PyramidGeometry.LENS_NEAR);
            shader.safeGetUniform("LensFar").set(p.maxDepth);
            shader.safeGetUniform("LensFocus").set(Math.max(1, p.getCenterDepth()));
            shader.safeGetUniform("ShadowTile").set(shadowTile);
            shader.safeGetUniform("Intensity").set(ClientConfigs.PROJECTOR_INTENSITY.get());
            shader.safeGetUniform("BeamStrength").set(ClientConfigs.PROJECTOR_FANCY_BEAM.get() ? ClientConfigs.PROJECTOR_BEAM_STRENGTH.get() : 0f);

            Vec2i screenSize = tile.getScreenPixelSize();
            ScreenFit.Bounds scrFit = tile.getVideoSource().getScreenFit()
                    .computeBounds(screenSize.x() / (float) screenSize.y());
            //no quad to shrink here, cropping is just a picture bigger than the beam
            shader.safeGetUniform("PictureScale").set(scrFit.quadScaleX() / scrFit.uScale(), scrFit.quadScaleY() / scrFit.vScale());

            boolean paused = tile.isPaused();
            //TODO: change ignoreDistanceIfZooming to take a block entity instead
            boolean shouldUpdate = !paused && ViewFinderController.ignoreDistanceIfZooming(LOD.at(tile))
                    .within(ClientConfigs.PROJECTOR_UPDATE_DISTANCE.get());
            TvScreenVertexConsumers.setProjecting(true);
            VertexConsumer vc = tile.getVideoSource().getScreenVertexConsumer(new TvScreenContext(tile, BUFFERS,
                    paused ? 1 : partialTick, shouldUpdate, screenSize));
            TvScreenVertexConsumers.setProjecting(false);

            Vec3[] corners = p.getFarCorners().clone();
            for (int i = 0; i < 4; i++) {
                corners[i] = corners[i].subtract(cameraPos);
            }
            for (int i = 0; i < 4; i++) {
                addVertex(vc, lens);
                addVertex(vc, lens);
                addVertex(vc, corners[(i + 1) % 4]);
                addVertex(vc, corners[i]);
            }
            for (Vec3 c : corners) {
                addVertex(vc, c);
            }

            // NO_DEPTH_TEST doesn't actually turn it off dumb
            RenderSystem.disableDepthTest();
            BUFFERS.endBatch();
            RenderSystem.enableDepthTest();
        }
        queue.clear();
        modelView.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    public static int getBackgroundColor() {
        return (wallColorCopy == null) ? 0 : wallColorCopy.getColorTextureId();
    }

    private static void copyBackgroundColor() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        int w = main.width;
        int h = main.height;
        if (wallColorCopy == null) {
            wallColorCopy = new TextureTarget(w, h, false, Minecraft.ON_OSX);
        } else if (wallColorCopy.width < w || wallColorCopy.height < h) {
            //this only grows. since we suppord many sizes, resizing back and forth each frame would suck
            wallColorCopy.resize(Math.max(w, wallColorCopy.width), Math.max(h, wallColorCopy.height), Minecraft.ON_OSX);
        }

        GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, wallColorCopy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, w, h, 0, 0, w, h, GL30C.GL_COLOR_BUFFER_BIT, GL30C.GL_NEAREST);
        main.bindWrite(false);
    }

    private static void setVec3(ShaderInstance shader, String name, Vec3 v) {
        shader.safeGetUniform(name).set((float) v.x, (float) v.y, (float) v.z);
    }

    private static void addVertex(VertexConsumer vc, Vec3 p) {
        vc.addVertex((float) p.x, (float) p.y, (float) p.z, -1, 0, 0,
                0, 0, 0, 1, 0);
    }


}
