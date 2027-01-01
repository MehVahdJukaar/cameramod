package net.mehvahdjukaar.vista.client.renderer;

import com.google.common.base.Suppliers;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.common.projector.ProjectorBlockEntity;
import net.mehvahdjukaar.vista.common.projector.PyramidGeometry;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.lwjgl.opengl.GL11C;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;


public class ProjectorShadowMapRenderer {

    private static final RandomSource RANDOM = RandomSource.create();
    //must be same as shader!
    //we holding at most 8x8 = 64 projector textures
    private static final int GRID_LEN = 8;
    private static final int GRID_CELLS = GRID_LEN * GRID_LEN;
    //square size for now. might want bigger later. this menas total texture size is 8x256 = 2048, should be good in most gpus
    //TODO: make this cofnig driven to match tv or its own config and derive max tile grid from this.
    private static final int TILE_PIXELS_SIZE = 256;
    private static final int FRAME_BUFFER_PIXEL_SIZE = TILE_PIXELS_SIZE * GRID_LEN;


    //MUST be our own. we cant use the world one. copies its fixed buffers tho, foil (and modded stuff) holds 2 buffers at once. field not getter, iris swaps that. Otherwise entities with those would crash
    //lazy since we early load this. must be safe
    private static final Supplier<MultiBufferSource.BufferSource> ENTITY_BUFFERS = Suppliers.memoize(() ->
            MultiBufferSource.immediateWithBuffers(
                    Util.make(new Object2ObjectLinkedOpenHashMap<>(), map ->
                            //keep accessor here because iris for some goddarn reason swaps these for empty even when shaderpack is on
                            Minecraft.getInstance().renderBuffers().bufferSource.fixedBuffers.keySet()
                                    .forEach(t -> map.put(t, new ByteBufferBuilder(t.bufferSize())))),
                    new ByteBufferBuilder(1536)));
    private static final Set<EntityType<?>> BROKEN_ENTITIES = new HashSet<>();

    private static final Cache<PyramidGeometry, VertexBuffer> BLOCK_MESHES = CacheBuilder.newBuilder()
            .expireAfterAccess(5, TimeUnit.SECONDS)
            .<PyramidGeometry, VertexBuffer>removalListener(n -> n.getValue().close())
            .build();

    private static RenderTarget frameBuff;
    //counter, this can overflow. good luck tho youd need 64 projectors.
    private static int lastTile;
    private static boolean rendering;

    public static int getDepthTexture() {
        return frameBuff == null ? 0 : frameBuff.getDepthTextureId();
    }

    //unlit color of whatever the lens sees first. what the wall is made of basically
    public static int getAlbedoTexture() {
        return frameBuff == null ? 0 : frameBuff.getColorTextureId();
    }

    public static boolean isRenderingShadowmap() {
        return rendering;
    }

    public static MultiBufferSource.BufferSource getBuffers() {
        return ENTITY_BUFFERS.get();
    }

    private static int nextTile(int tile) {
        return (tile + 1) % GRID_CELLS;
    }

    private static Vec2i getTilePixelCoord(int tile) {
        return new Vec2i((tile % GRID_LEN) * TILE_PIXELS_SIZE, (tile / GRID_LEN) * TILE_PIXELS_SIZE);
    }

    public static int render(PyramidGeometry vol, Level level, List<Entity> entities, float partialTick) {
        if (frameBuff == null) {
            frameBuff = new TextureTarget(FRAME_BUFFER_PIXEL_SIZE, FRAME_BUFFER_PIXEL_SIZE, true, Minecraft.ON_OSX);
            frameBuff.setFilterMode(GL11C.GL_LINEAR);
        }
        lastTile = nextTile(lastTile);
        Vec2i pos = getTilePixelCoord(lastTile);
        int x = pos.x();
        int y = pos.y();

        //like mirror and camera, same state babysiting here
        Matrix4f oldProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting oldSorting = RenderSystem.getVertexSorting();
        Matrix4fStack modelView = RenderSystem.getModelViewStack();


        modelView.pushMatrix();

        modelView.identity();
        RenderSystem.applyModelViewMatrix();

        RenderSystem.setProjectionMatrix(vol.getLensRelativeToLensClip(), VertexSorting.DISTANCE_TO_ORIGIN); //sorting doesnt matter, nothing translucent

        frameBuff.bindWrite(false);
        //set pixels dimensions of our view
        RenderSystem.viewport(x, y, TILE_PIXELS_SIZE, TILE_PIXELS_SIZE);


        clearTile(x, y);

        //setup our state stuff
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11C.GL_LEQUAL);
        float oldFogStart = RenderSystem.getShaderFogStart();
        FogRenderer.setupNoFog();


        //both sides so single quads cast too. acne bias is in projector.fsh, map is exact depth
        RenderSystem.disableCull();
        rendering = true;

        drawBlocks(vol, level);
        drawEntitiesAndBE(vol, level, entities, partialTick);

        rendering = false;

        //restore everything, in reverse.
        RenderSystem.enableCull();
        RenderSystem.setShaderFogStart(oldFogStart);
        modelView.popMatrix();

        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(oldProj, oldSorting);
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);

        //return the tile we are at.
        return lastTile;
    }

    //TODO: maybe these 2 could be better inside the geometry
    private static void clearTile(int x, int y) {
        //hack. clear would clear entire atlas. we just want to clear our tile
        RenderSystem.enableScissor(x, y, TILE_PIXELS_SIZE, TILE_PIXELS_SIZE);
        RenderSystem.clearColor(1, 1, 1, 1);
        RenderSystem.clear(GL11C.GL_DEPTH_BUFFER_BIT | GL11C.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.disableScissor();
    }

    private static void drawBlocks(PyramidGeometry surface, Level level) {
        //teturing is needed for cutout stuff so we its transparent areas dont contribute
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
        RenderSystem.setShaderColor(1, 1, 1, 1);

        VertexBuffer mesh = BLOCK_MESHES.asMap().computeIfAbsent(surface, s -> buildBlockMesh(s, level));
        if (mesh != null) {
            mesh.bind();
            mesh.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
            VertexBuffer.unbind();
        }
    }

    @Nullable
    private static VertexBuffer buildBlockMesh(PyramidGeometry surface, Level level) {
        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();


        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        VertexConsumer wrapped = new UnshadedVertexConsumer(builder);

        PoseStack poseStack = new PoseStack();
        for (BlockPos pos : surface.getShadowCasters()) {
            //all here is relative to projector so floats stay small. reducing float error
            Vec3 offset = Vec3.atLowerCornerOf(pos).subtract(surface.origin);
            poseStack.pushPose();
            poseStack.translate(offset.x, offset.y, offset.z);
            dispatcher.renderBatched(level.getBlockState(pos), pos, level, poseStack, wrapped, true, RANDOM);
            poseStack.popPose();
        }
        MeshData mesh = builder.build();
        if (mesh == null) return null;
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(mesh);
        VertexBuffer.unbind();
        return buffer;
    }

    private static void drawEntitiesAndBE(PyramidGeometry surface, Level level, List<Entity> entities, float partialTick) {
        MultiBufferSource.BufferSource buffers = getBuffers();
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        dispatcher.setRenderShadow(false);
        PoseStack poseStack = new PoseStack();
        for (Entity e : entities) {
            if (BROKEN_ENTITIES.contains(e.getType())) continue;
            Vec3 p = e.getPosition(partialTick).subtract(surface.origin);
            try {
                dispatcher.render(e, p.x, p.y, p.z, Mth.lerp(partialTick, e.yRotO, e.getYRot()), partialTick,
                        poseStack, buffers, LightTexture.FULL_BRIGHT);
            } catch (Exception ex) {
                //some mod renderer doesnt like our buffers. not worth a crash for a shadow
                BROKEN_ENTITIES.add(e.getType());
                poseStack = new PoseStack();
                VistaMod.LOGGER.error("Failed to render {} in projector shadow map, skipping it from now on", e.getType(), ex);
            }
        }
        dispatcher.setRenderShadow(true);

        BlockEntityRenderDispatcher disp = Minecraft.getInstance().getBlockEntityRenderDispatcher();
        for (BlockPos pos : surface.getShadowCasters()) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null || be instanceof ProjectorBlockEntity) continue;
            Vec3 p = Vec3.atLowerCornerOf(pos).subtract(surface.origin);
            poseStack.pushPose();
            poseStack.translate(p.x, p.y, p.z);
            disp.render(be, partialTick, poseStack, buffers);
            poseStack.popPose();
        }
        buffers.endBatch();
    }
}
