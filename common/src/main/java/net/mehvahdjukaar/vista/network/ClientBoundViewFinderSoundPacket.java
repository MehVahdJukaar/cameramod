package net.mehvahdjukaar.vista.network;

import net.mehvahdjukaar.moonlight.api.platform.network.Message;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.common.sound.QueuedSound;
import net.mehvahdjukaar.vista.common.view_finder.ViewFinderBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

public record ClientBoundViewFinderSoundPacket(BlockPos viewFinderPos, List<QueuedSound> sounds) implements Message {
    private static final StreamCodec<RegistryFriendlyByteBuf, List<QueuedSound>> SOUNDS_CODEC =
            QueuedSound.STREAM_CODEC.apply(ByteBufCodecs.list());

    public static final TypeAndCodec<RegistryFriendlyByteBuf, ClientBoundViewFinderSoundPacket> CODEC =
            Message.makeType(VistaMod.res("s2c_view_finder_sound"), ClientBoundViewFinderSoundPacket::new);

    public ClientBoundViewFinderSoundPacket(RegistryFriendlyByteBuf buf) {
        this(buf.readBlockPos(), SOUNDS_CODEC.decode(buf));
    }

    @Override
    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(viewFinderPos);

        SOUNDS_CODEC.encode(buf, sounds);
    }

    @Override
    public void handle(Context context) {
        if (context.getPlayer().level().getBlockEntity(viewFinderPos) instanceof ViewFinderBlockEntity vf) {
            vf.getSoundQueue().addAll(sounds);
        }
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return CODEC.type();
    }
}
