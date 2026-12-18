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
}