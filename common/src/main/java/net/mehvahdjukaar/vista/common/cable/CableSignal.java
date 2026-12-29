package net.mehvahdjukaar.vista.common.cable;

import com.mojang.serialization.Codec;

//strength is 0 to 1, not saved
public record CableSignal(CableChannel channel, float strength) {

    public static final Codec<CableSignal> CODEC = CableChannel.CODEC.xmap(c -> new CableSignal(c, 1), CableSignal::channel);

}
