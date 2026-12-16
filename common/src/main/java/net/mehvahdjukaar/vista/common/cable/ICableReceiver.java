package net.mehvahdjukaar.vista.common.cable;

import net.minecraft.core.BlockPos;

import java.util.List;

public interface ICableReceiver {

    List<BlockPos> getCablePositions();


    void setCableChannels(List<CableChannel> channels);

}
