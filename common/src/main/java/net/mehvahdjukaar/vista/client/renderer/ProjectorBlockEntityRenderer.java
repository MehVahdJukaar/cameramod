package net.mehvahdjukaar.vista.client.renderer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.candlelight.api.VirtualOverride;
import net.mehvahdjukaar.moonlight.api.client.util.LOD;
import net.mehvahdjukaar.moonlight.api.platform.PlatHelper;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.VistaModClient;
import net.mehvahdjukaar.vista.client.textures.ScreenFit;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;


public class ProjectorBlockEntityRenderer implements BlockEntityRenderer<ProjectorBlockEntity> {
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new ByteBufferBuilder(1536));
    private static final Deque<List<ProjectorBlockEntity>> QUEUES = new ArrayDeque<>();

    public ProjectorBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return ClientConfigs.PROJECTOR_RENDER_DISTANCE.get();
    }

    @Override
    public boolean shouldRenderOffScreen(ProjectorBlockEntity blockEntity) {
        return PlatHelper.getPlatform().isFabric() || blockEntity.getProjection() != null;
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
            //A shaderpack replaced our shader and we cant project with theirs
            if (VistaModClient.PROJECTOR_SHADER.get() == GameRenderer.getRendertypeEntityTranslucentEmissiveShader()) {
                return;
            }
            LOD lod = LOD.at(tile);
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
        }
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

        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.set(cameraRotation);
        RenderSystem.applyModelViewMatrix();

        for (ProjectorBlockEntity tile : queue) {
            PyramidGeometry p = tile.getProjection();
            if (p == null) {
                continue;
            }

            int shadowTile = ProjectorShadowMap.render(p, tile.getLevel());

            ShaderInstance shader = VistaModClient.PROJECTOR_SHADER.get();
            Vec3 lens = p.origin.subtract(cameraPos);
            setVec3(shader, "CameraToProjectorLens", lens);
            Matrix4f cameraRelativeToLensClip = p.getLensRelativeToLensClip()
                    .translate((float) -lens.x, (float) -lens.y, (float) -lens.z);
            shader.safeGetUniform("CameraRelativeToLensClip").set(cameraRelativeToLensClip);
            shader.safeGetUniform("LensTanHalfFov").set(p.tanHalfFov * p.aspectRatio, p.tanHalfFov);
            shader.safeGetUniform("LensNear").set(PyramidGeometry.LENS_NEAR);
            shader.safeGetUniform("LensFar").set(p.maxDepth);
            shader.safeGetUniform("ShadowTile").set(shadowTile);

            Vec2i screenSize = tile.getScreenPixelSize();
            ScreenFit.Bounds scrFit = tile.getVideoSource().getScreenFit()
                    .computeBounds(screenSize.x() / (float) screenSize.y());
            //no quad to shrink here, cropping is just a picture bigger than the beam
            shader.safeGetUniform("PictureScale").set(scrFit.quadScaleX() / scrFit.uScale(), scrFit.quadScaleY() / scrFit.vScale());

            boolean paused = tile.isPaused();
            boolean shouldUpdate = !paused && LOD.at(tile)
                    .within(ClientConfigs.PROJECTOR_UPDATE_DISTANCE.get());
            float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            TvScreenVertexConsumers.setProjecting(true);
            VertexConsumer vc = tile.getVideoSource().getVideoFrameBuilder(tile, paused ? 1 : partialTick, BUFFERS,
                    shouldUpdate, screenSize, screenSize, tile.getPlaybackTicks(), paused,
                    tile.fadeAnimation, tile.endermanLook.animation, tile.showsTime());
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

    private static void setVec3(ShaderInstance shader, String name, Vec3 v) {
        shader.safeGetUniform(name).set((float) v.x, (float) v.y, (float) v.z);
    }

    private static void addVertex(VertexConsumer vc, Vec3 p) {
        vc.addVertex((float) p.x, (float) p.y, (float) p.z, -1, 0, 0,
                0, 0, 0, 1, 0);
    }


}
