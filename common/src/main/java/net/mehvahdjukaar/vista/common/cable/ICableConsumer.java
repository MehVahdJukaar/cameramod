package net.mehvahdjukaar.vista.common.cable;

import net.minecraft.core.BlockPos;

import java.util.List;

//tv or projector
public interface ICableConsumer {

    BlockPos getReceiverPos();

    //or nodes it reaches directly
    List<BlockPos> getPossibleCablePositions();

    void setCableChannels(List<CableSignal> signals);

}
