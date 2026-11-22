package net.mehvahdjukaar.vista.client.renderer;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.mehvahdjukaar.vista.common.projector.PyramidGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.lwjgl.opengl.GL11C;


public class ProjectorShadowMap {

    private static final RandomSource RANDOM = RandomSource.create();
    private static final int SIZE = 512;

    private static RenderTarget frameBuff;

    public static void render(PyramidGeometry vol, Level level) {
        if (frameBuff == null) {
            frameBuff = new TextureTarget(SIZE, SIZE, true, Minecraft.ON_OSX);
        }

        //like mirror and camera, same state babysiting here
        Matrix4f oldProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting oldSorting = RenderSystem.getVertexSorting();
        Matrix4fStack modelView = RenderSystem.getModelViewStack();


        modelView.pushMatrix();

        modelView.identity();
        RenderSystem.applyModelViewMatrix();

        RenderSystem.setProjectionMatrix(vol.getLensRelativeToLensClip(), VertexSorting.DISTANCE_TO_ORIGIN); //sorting doesnt matter, nothing translucent

        frameBuff.bindWrite(true);
        RenderSystem.clear(GL11C.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);

        //setup our state stuff
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.colorMask(false, false, false, false);


        drawBlocks(vol, level);

        //restore everything, in reverse.
        RenderSystem.colorMask(true, true, true, true);
        modelView.popMatrix();

        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(oldProj, oldSorting);
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    private static void drawBlocks(PyramidGeometry surface, Level level) {
        //teturing is needed for cutout stuff so we its transparent areas dont contribute
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();


        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);

        PoseStack poseStack = new PoseStack();
        for (BlockPos pos : surface.getShadowCasters()) {
            //all here is relative to projector so floats stay small. reducing float error
            Vec3 offset = Vec3.atLowerCornerOf(pos).subtract(surface.origin);
            poseStack.pushPose();
            poseStack.translate(offset.x, offset.y, offset.z);
            dispatcher.renderBatched(level.getBlockState(pos), pos, level, poseStack, builder, true, RANDOM);
            poseStack.popPose();
        }
        MeshData mesh = builder.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
    }
}
