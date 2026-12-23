package net.mehvahdjukaar.vista.client.renderer;

import net.mehvahdjukaar.moonlight.api.integration.SableCompat;
import net.mehvahdjukaar.vista.api.VistaClientApi;
import net.mehvahdjukaar.vista.integration.sable.VistaSableCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.UnaryOperator;

public class OcclusionChecker {
    @Nullable
    private static Frustum mainFrustum;

    public static void setMainFrustum(Frustum frustum) {
        mainFrustum = frustum;
    }

    public static boolean isOccluded(BlockEntity screen, AABB box, Direction facing, float partialTicks) {
        if (VistaClientApi.isOtherModRenderingExtraView()) {
            return false;
        }
        //fake level,
        if (screen.getLevel() != Minecraft.getInstance().level) {
            return false;
        }
        //cheap one first
        return isOutsideFrustum(screen, box, partialTicks) || isCulledByGeometry(screen, box, facing, partialTicks);
    }

    private static boolean isOutsideFrustum(BlockEntity screen, AABB box, float partialTicks) {
        if (mainFrustum == null) return false;
        Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 center = SableCompat.projectOutOfSubLevel(screen, box.getCenter(), partialTicks);

        double distToEye = center.distanceTo(camPos);
        //max size, encapsulating cube
        double size = Mth.length(box.getXsize(), box.getYsize(), box.getZsize());
        //adds a bit of padding, scaled by distToEye so it degrees doesn't vary when at distance (around 14 deg)
        size += distToEye * 0.5;
        return !mainFrustum.isVisible(AABB.ofSize(center, size, size, size));
    }


    //only full opaque blocks count aswalls
    private static boolean isCulledByGeometry(BlockEntity be, AABB box, Direction facing, float partialTicks) {
        Level level = be.getLevel();
        Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

        boolean facesX = facing.getAxis() == Direction.Axis.X;
        double depth = facesX ? box.getXsize() : box.getZsize();
        double width = facesX ? box.getZsize() : box.getXsize();
        double height = box.getYsize();

        double inset = 0.05;

        Vec3 faceCenter = box.getCenter().relative(facing, depth / 2 + inset);
        Vec3 worldCenter = SableCompat.projectOutOfSubLevel(be, faceCenter, partialTicks);

        //more rays before here
        double closeRange = 8;
        boolean isClose = camPos.distanceToSqr(worldCenter) < (closeRange * closeRange);
        double spacing = isClose ? 0.5 : 1;
        int maxSamples = 8;
        int columns = Math.min(maxSamples, Mth.ceil(width / spacing));
        int rows = Math.min(maxSamples, Mth.ceil(height / spacing));

        Direction side = facing.getClockWise();
        double gridWidth = width - inset * 2;
        double gridHeight = height - inset * 2;
        double stepX = gridWidth / columns;
        double stepY = gridHeight / rows;
        Vec3 corner = faceCenter.relative(side, -gridWidth / 2).subtract(0, gridHeight / 2, 0);

        AABB rayArea = new AABB(camPos, worldCenter).inflate(width, height, width);
        var shipSpaces = VistaSableCompat.getSubLevelSpacesIn(level, rayArea, partialTicks);

        for (int i = 0; i <= columns; i++) {
            for (int j = 0; j <= rows; j++) {
                Vec3 target = corner.relative(side, i * stepX).add(0, j * stepY, 0);
                Vec3 worldTarget = SableCompat.projectOutOfSubLevel(be, target, partialTicks);
                if (!isSightBlocked(level, shipSpaces, camPos, worldTarget)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isSightBlocked(Level level, List<UnaryOperator<Vec3>> shipSpaces, Vec3 eye, Vec3 target) {
        if (isRayBlocked(level, eye, target)) return true;

        //and check ships too
        for (var toShip : shipSpaces) {
            if (isRayBlocked(level, toShip.apply(eye), toShip.apply(target))) {
                return true;
            }
        }
        return false;
    }

    //to be blocked we want a solid renreder full cube to be safe
    private static boolean isRayBlocked(BlockGetter level, Vec3 from, Vec3 to) {
        return BlockGetter.traverseBlocks(from, to, level,
                (l, p) -> l.getBlockState(p).isSolidRender(l, p) ? Boolean.TRUE : null,
                l -> Boolean.FALSE);
    }
}
