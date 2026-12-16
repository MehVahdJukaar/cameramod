package net.mehvahdjukaar.vista.common.cable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;


//merely used for blocks whose BE lives elsewhere. just so one isn't forced to implement IConnectedBlock
public interface ICableDeviceProvider {

    @Nullable
    Object getCableDevice(Level level, BlockPos pos, BlockState state);

}
