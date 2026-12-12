package net.mehvahdjukaar.vista.integration.sable;

import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class SableCompatClient {

    public static boolean isOnSubLevel(BlockEntity be) {
        return SableCompanion.INSTANCE.getContainingClient(be) != null;
    }

    public static Vec3 projectOutOfSubLevel(BlockEntity be, Vec3 pos) {
        ClientSubLevelAccess subLevel = SableCompanion.INSTANCE.getContainingClient(be);
        return subLevel == null ? pos : subLevel.renderPose().transformPosition(pos);
    }

    public static Vec3 projectIntoSubLevel(BlockEntity be, Vec3 worldPos, float partialTicks) {
        ClientSubLevelAccess subLevel = SableCompanion.INSTANCE.getContainingClient(be);
        return subLevel == null ? worldPos : subLevel.renderPose(partialTicks).transformPositionInverse(worldPos);
    }

    public static Vec3 projectIntoSubLevel(BlockEntity be, Vec3 worldPos) {
        ClientSubLevelAccess subLevel = SableCompanion.INSTANCE.getContainingClient(be);
        return subLevel == null ? worldPos : subLevel.renderPose().transformPositionInverse(worldPos);
    }


    public static Vec3 projectOutOfSubLevel(BlockEntity be, Vec3 localPos, float partialTicks) {
        ClientSubLevelAccess sa = SableCompanion.INSTANCE.getContainingClient(be);
        return sa == null ? localPos : sa.renderPose(partialTicks).transformPosition(localPos);
    }

    public static List<ClientSubLevelAccess> getSubLevelsIn(Level level, AABB area) {
        List<ClientSubLevelAccess> ships = new ArrayList<>();
        var bounds = new BoundingBox3d(area.minX, area.minY, area.minZ, area.maxX, area.maxY, area.maxZ);
        for (var s : SableCompanion.INSTANCE.getAllIntersecting(level, bounds)) {
            if (s instanceof ClientSubLevelAccess c) {
                ships.add(c);
            }
        }
        return ships;
    }
}
