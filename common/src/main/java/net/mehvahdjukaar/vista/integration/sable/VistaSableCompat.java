package net.mehvahdjukaar.vista.integration.sable;

import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import net.mehvahdjukaar.moonlight.api.integration.SableCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

public class VistaSableCompat {

    @Nullable
    public static ChunkPos projectChunkOutOfSubLevel(Level level, BlockPos plotPos) {
        if (SableCompat.isUnresolvedPlot(level, plotPos)) {
            return null;
        }
        return new ChunkPos(BlockPos.containing(SableCompat.projectOutOfSubLevel(level, Vec3.atCenterOf(plotPos))));
    }

    //nonsense so we dont have sable imports here
    public static List<UnaryOperator<Vec3>> getSubLevelSpacesIn(Level level, AABB area, float partialTicks) {
        List<UnaryOperator<Vec3>> spaces = new ArrayList<>();
        for (var s : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(area))) {
            if (s instanceof ClientSubLevelAccess c) {
                var pose = c.renderPose(partialTicks);
                spaces.add(pose::transformPositionInverse);
            }
        }

        return spaces;
    }

}
