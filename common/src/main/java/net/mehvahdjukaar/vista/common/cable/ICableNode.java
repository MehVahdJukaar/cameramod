package net.mehvahdjukaar.vista.common.cable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public interface ICableNode {

    void addConnectedPositions(Level level, BlockPos pos, BlockState state, List<BlockPos> out);

    default boolean canConnectFrom(Level level, BlockPos pos, BlockState state, BlockPos from) {
        return true;
    }

    //0 to 1. 1 is connection without noise
    default float getConnectionStrength(Level level, BlockPos pos, BlockState state, BlockPos to) {
        return 1;
    }
}