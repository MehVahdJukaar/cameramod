package net.mehvahdjukaar.vista.integration.sable;

import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Position;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

//4 ip
@Deprecated(forRemoval = true)
public class SableCompat {

    @Deprecated(forRemoval = true)
    public static boolean isOnSubLevel(Level level, BlockPos pos) {
        return SableCompanion.INSTANCE.isInPlotGrid(level, pos);
    }

    @Deprecated(forRemoval = true)
    public static Vec3 projectOutOfSubLevel(Level level, Vec3 pos) {
        return SableCompanion.INSTANCE.projectOutOfSubLevel(level, (Position) pos);
    }

    @Deprecated(forRemoval = true)
    public static Quaternionf rotateOutOfSubLevel(Level level, BlockPos pos, Quaternionf rot) {
        SubLevelAccess subLevel = SableCompanion.INSTANCE.getContaining(level, pos);
        if (subLevel != null) rot.premul(new Quaternionf(subLevel.logicalPose().orientation()));
        return rot;
    }

    @Deprecated(forRemoval = true)
    @Nullable
    public static ChunkPos projectChunkOutOfSubLevel(Level level, BlockPos plotPos) {
        Vec3 world = SableCompanion.INSTANCE.projectOutOfSubLevel(level, (Position) Vec3.atCenterOf(plotPos));
        if (SableCompanion.INSTANCE.isInPlotGrid(level, world)) return null;
        return new ChunkPos(BlockPos.containing(world));
    }
}
