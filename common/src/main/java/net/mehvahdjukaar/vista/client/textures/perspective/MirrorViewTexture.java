package net.mehvahdjukaar.vista.client.textures.perspective;

import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.api.client.VistaPass;
import net.mehvahdjukaar.vista.client.MirrorReflection;
import net.mehvahdjukaar.vista.client.renderer.MirrorBlockEntityRenderer;
import net.mehvahdjukaar.vista.client.renderer.OcclusionChecker;
import net.mehvahdjukaar.vista.common.mirror.MirrorBlock;
import net.mehvahdjukaar.vista.common.mirror.MirrorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public class MirrorViewTexture extends OffAxisViewTexture<MirrorBlockEntity> {

    private static final double FRAME_BLOCKS = 2.0 / 16.0;

    public MirrorViewTexture(ResourceLocation resourceLocation, int width, int height,
                                   UUID id, int recursionDepth, List<UUID> parentChain) {
        super(resourceLocation, width, height, id, recursionDepth, parentChain);
    }

    @Override
    public VistaPass.Kind getPassKind() {
        return VistaPass.Kind.MIRROR;
    }

    @Override
    protected boolean isVisibleToPlayer(MirrorBlockEntity mirror) {
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        AABB bb = MirrorBlockEntityRenderer.getMirrorBounds(mirror);

        return !OcclusionChecker.isOccluded(mirror, bb, mirror.getBlockState().getValue(MirrorBlock.FACING), pt);
    }

    @Nullable
    @Override
    protected OffAxisViewTexture.ViewPlane getViewPlane(MirrorBlockEntity mirror, Vec3 eye) {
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
        if (!reflection.viewerInFront()) return null;

        Vec3 bfsStart = groupCenter.add(normal.scale(1.0));
        return new ViewPlane(groupCenter, halfW, halfH, normal, reflection.reflectedEye(), bfsStart);
    }
}
