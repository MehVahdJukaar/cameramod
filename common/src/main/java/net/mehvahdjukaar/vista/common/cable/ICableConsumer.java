package net.mehvahdjukaar.vista.common.cable;

import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Map;
import java.util.UUID;

//tv or projector
public interface ICableConsumer {

    List<BlockPos> getPossibleCablePositions();

    void setCableChannels(List<CableChannel> channels);

    default void setChannelStrength(Map<UUID, Float> strength) {
    }

}
