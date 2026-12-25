package net.mehvahdjukaar.vista.common.cable;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public interface ICableSupport {

    boolean canSupportCable(BlockState state, Direction side);
}
