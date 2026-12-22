package net.mehvahdjukaar.vista.network;

import net.mehvahdjukaar.moonlight.api.platform.network.Message;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.common.cassette.BurnedCassetteItem;
import net.mehvahdjukaar.vista.common.wave_gate.WaveGateBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public record ServerBoundSyncBurnedCassettePacket(
        InteractionHand hand, String url) implements Message {

    public static final TypeAndCodec<RegistryFriendlyByteBuf, ServerBoundSyncBurnedCassettePacket> CODEC = Message.makeType(
            VistaMod.res("c2s_set_cassette_url"), ServerBoundSyncBurnedCassettePacket::new);

    public ServerBoundSyncBurnedCassettePacket(RegistryFriendlyByteBuf buf) {
        this(buf.readEnum(InteractionHand.class), buf.readUtf());
    }

    @Override
    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeEnum(this.hand);
        buf.writeUtf(this.url);
    }

    @Override
    public void handle(Context context) {
        if (!url.isBlank()) {
            if (context.getPlayer() instanceof ServerPlayer p && WaveGateBlockEntity.canBeEditedBy(p)) {
                ItemStack stack = p.getItemInHand(hand);
                if (stack.getItem() instanceof BurnedCassetteItem && BurnedCassetteItem.getUrl(stack).isEmpty()) {
                    stack.set(VistaMod.URL_COMPONENT.get(), this.url);
                }
            }
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return CODEC.type();
    }
}
