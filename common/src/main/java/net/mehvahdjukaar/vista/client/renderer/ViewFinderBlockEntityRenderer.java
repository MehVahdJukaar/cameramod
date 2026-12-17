package net.mehvahdjukaar.vista.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.moonlight.api.util.math.EntityAngles;
import net.mehvahdjukaar.vista.VistaModClient;
import net.mehvahdjukaar.vista.api.VistaClientApi;
import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.mehvahdjukaar.vista.common.mob_gaze.GazeRedirect;
import net.mehvahdjukaar.vista.common.view_finder.ViewFinderBlock;
import net.mehvahdjukaar.vista.common.view_finder.ViewFinderBlockEntity;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.VisibleForDebug;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;


public class ViewFinderBlockEntityRenderer implements BlockEntityRenderer<ViewFinderBlockEntity> {

    private final ModelPart head;
    private final ModelPart legs;
    private final ModelPart legsVisual;
    private final ModelPart pivot;
    private final ModelPart lens;
    private final ModelPart base;
    private final ModelPart model;


    public ViewFinderBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        ModelPart model = context.bakeLayer(VistaModClient.VIEWFINDER_MODEL);
        this.legs = model.getChild("legs");
        this.legsVisual = legs.getChild("legs_visual");
        this.pivot = legs.getChild("head_pivot");
        this.head = pivot.getChild("head");
        this.lens = pivot.getChild("lens");
        this.base = model.getChild("base");
        this.model = model;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public boolean shouldRender(ViewFinderBlockEntity blockEntity, Vec3 cameraPos) {
        return BlockEntityRenderer.super.shouldRender(blockEntity, cameraPos) && !blockEntity.isInvisible();
    }

    @Override
    public void render(ViewFinderBlockEntity tile, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                       int packedLight, int packedOverlay) {
        this.renderModel(tile, partialTick, poseStack, bufferSource, packedLight, packedOverlay);

        if (ClientConfigs.rendersDebug()) {
            renderDebug(tile, poseStack, bufferSource);
        }
    }


    public void renderModel(ViewFinderBlockEntity tile, float partialTick, PoseStack poseStack,
                            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {

        boolean isControlledByLocalInstance = ViewFinderController.isActiveFor(tile);

        poseStack.pushPose();

        poseStack.translate(0.5, 0.5, 0.5);

        // Base rotation (block orientation)
        Quaternionf cannonBaseRot =
                tile.getBlockState()
                        .getValue(ViewFinderBlock.FACING)
                        .getOpposite()
                        .getRotation();

        Quaternionf cannonHeadRot = tile.getLocalOrientation(partialTick);

        // Move into base space
        poseStack.mulPose(cannonBaseRot);


        // Compute head rotation relative to base
        Quaternionf localRot = new Quaternionf(cannonBaseRot)
                .invert()
                .mul(cannonHeadRot);

        EntityAngles angles = EntityAngles.fromQuaternion(localRot);

        float yaw = angles.yawRad();
        float pitch = angles.pitchRad();

        this.legs.yRot = -yaw;
        this.pivot.xRot = pitch;
        this.pivot.zRot = 0;

        this.legsVisual.visible = !isControlledByLocalInstance;
        this.head.visible = !isControlledByLocalInstance;
        this.base.visible = true;
        this.lens.visible = false;

        VertexConsumer builder = VistaModClient.VIEW_FINDER_MATERIAL.buffer(bufferSource, RenderType::entitySolid);
        this.model.render(poseStack, builder, packedLight, packedOverlay);

        ItemStack lens = tile.getDisplayedItem();
        if (!isControlledByLocalInstance && !lens.isEmpty() &&
                !VistaLevelRenderer.isViewFinderRenderingLiveFeed(tile)) {

            this.base.visible = false;
            this.legsVisual.visible = false;
            this.head.visible = false;
            this.lens.visible = true;


            ResourceLocation lensTexture = VistaClientApi.getLensFor(lens).getTexture(lens);
            VertexConsumer lensBuilder = bufferSource.getBuffer(RenderType.entityCutoutNoCull(lensTexture));
            this.model.render(poseStack, lensBuilder, packedLight, packedOverlay);

            ResourceLocation emissiveTexture = VistaModClient.VIEW_FINDER_LENS_EMISSIVE_TEXTURES.apply(lens.getItem());
            if (emissiveTexture != null) {
                VertexConsumer emissiveBuilder = bufferSource.getBuffer(RenderType.breezeEyes(emissiveTexture));
                //int eyeLight = LightTexture.pack(LightTexture.FULL_BLOCK, LightTexture.sky(packedLight));
                this.model.render(poseStack, emissiveBuilder, packedLight, packedOverlay);
            }
        }
        poseStack.popPose();
    }


    public static LayerDefinition createMesh() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition legs = partdefinition.addOrReplaceChild("legs", CubeListBuilder.create(),
                PartPose.ZERO);

        legs.addOrReplaceChild("legs_visual", CubeListBuilder.create()
                        .texOffs(0, 36).addBox(5.0F, -4.0F, -2.0F, 2.0F, 10.0F, 4.0F)
                        .texOffs(12, 36).addBox(-7.0F, -4.0F, -2.0F, 2.0F, 10.0F, 4.0F),
                PartPose.ZERO);

        PartDefinition pivot = legs.addOrReplaceChild("head_pivot", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, -0.1745F, 0.0F, 0.0F));

        pivot.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 16)
                        .addBox(-5.0F, -6.0F, -4F, 10.0F, 12.0F, 8.0F),
                PartPose.ZERO);

        partdefinition.addOrReplaceChild("base", CubeListBuilder.create()
                        .texOffs(0, 0)
                        .addBox(-7.0F, 6.0F, -7.0F, 14.0F, 2.0F, 14.0F),
                PartPose.ZERO);

        //camera lens
        pivot.addOrReplaceChild("lens", CubeListBuilder.create()
                        .texOffs(0, 0)
                        .addBox(-3.0F, -4.0F, -5.0F, 6.0F, 6.0F, 1.0F),
                PartPose.rotation(0, Mth.PI, 0));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @VisibleForDebug
    @Nullable
    public static GazeRedirect.Ray debugLastCameraRay = null;

    private static void renderDebug(ViewFinderBlockEntity tile, PoseStack poseStack, MultiBufferSource bufferSource) {

        GazeRedirect.Ray ray = debugLastCameraRay;
        if (ray != null) {
            poseStack.pushPose();
            Vec3 pos = ray.origin().subtract(Vec3.atLowerCornerOf(tile.getBlockPos()));
            poseStack.translate(pos.x, pos.y, pos.z);
            PoseStack.Pose pose = poseStack.last();
            VertexConsumer vc = bufferSource.getBuffer(RenderType.lines());
            vc.addVertex(pose, 0, 0, 0)
                    .setColor(255, 0, 255, 255)
                    .setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, 0, 1, 0)
                    .setColor(255, 0, 255, 255)
                    .setNormal(pose, 0, 1, 0);
            EntityAngles angles = EntityAngles.fromQuaternion(tile.getLocalOrientation(1));

            float tileYaw = angles.yaw();
            float tilePitch = angles.pitch();
            var tileView = Vec3.directionFromRotation(tilePitch, tileYaw).normalize();
            vc.addVertex(pose, 0, 0, 0)
                    .setColor(30, 30, 255, 255)
                    .setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, (float) tileView.x, (float) tileView.y, (float) tileView.z)
                    .setColor(30, 30, 255, 255)
                    .setNormal(pose, 0, 1, 0);

            Vec3 view = ray.dir();
            vc.addVertex(pose, 0, 0, 0)
                    .setColor(30, 255, 30, 255)
                    .setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, (float) view.x, (float) view.y, (float) view.z)
                    .setColor(30, 255, 30, 255)
                    .setNormal(pose, 0, 1, 0);

            poseStack.popPose();
        }
    }
}
