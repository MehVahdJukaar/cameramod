package net.mehvahdjukaar.vista.client.renderer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.candlelight.api.VirtualOverride;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.VistaModClient;
import net.mehvahdjukaar.vista.client.textures.TvScreenVertexConsumers;
import net.mehvahdjukaar.vista.common.projector.ProjectorBlockEntity;
import net.mehvahdjukaar.vista.common.projector.PyramidGeometry;
import net.minecraft.client.Minecraft;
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
        return 96;
    }

    @Override
    public boolean shouldRenderOffScreen(ProjectorBlockEntity blockEntity) {
        return true;
    }

    //TODO: fabric
    @VirtualOverride("neoforge")
    public AABB getRenderBoundingBox(ProjectorBlockEntity tile) {
        return new AABB(tile.getBlockPos()).inflate(32);
    }

    @Override
    public void render(ProjectorBlockEntity tile, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                       int light, int overlay) {
        if (tile.getProjection() != null) {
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

            ProjectorShadowMap.render(p, tile.getLevel());

            ShaderInstance shader = VistaModClient.PROJECTOR_SHADER.get();
            Vec3 lens = p.origin.subtract(cameraPos);
            Matrix4f cameraRelativeToLensClip = p.getLensRelativeToLensClip()
                    .translate((float) -lens.x, (float) -lens.y, (float) -lens.z);
            shader.safeGetUniform("CameraRelativeToLensClip").set(cameraRelativeToLensClip);
            shader.safeGetUniform("LensFar").set(p.maxDepth);

            Vec2i screenSize = tile.getScreenPixelSize();

            boolean paused = tile.isPaused();
            float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            TvScreenVertexConsumers.setProjecting(true);
            VertexConsumer vc = tile.getVideoSource().getVideoFrameBuilder(tile, paused ? 1 : partialTick, BUFFERS,
                    !paused, screenSize, screenSize, tile.getPlaybackTicks(), paused,
                    tile.fadeAnimation, tile.endermanLook.animation, tile.showsTime());
            TvScreenVertexConsumers.setProjecting(false);

            Vec3 far = p.origin.add(p.forward.scale(p.maxDepth));
            Vec3 cx = p.right.scale(p.tanHalfFov*p.aspectRatio*p.maxDepth);
            Vec3 cy = p.up.scale(p.tanHalfFov*p.maxDepth);
            Vec3[] corners = {far.subtract(cx).subtract(cy), far.add(cx).subtract(cy), far.add(cx).add(cy), far.subtract(cx).add(cy)};
            for (int i = 0; i < 4; i++) {
                corners[i] = corners[i].subtract(cameraPos);
            }
            for (int i = 0; i < 4; i++) {
                addVertex(vc, lens);
                addVertex(vc, lens);
                addVertex(vc, corners[(i + 1) % 4]);
                addVertex(vc, corners[i]);
            }

            BUFFERS.endBatch();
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
