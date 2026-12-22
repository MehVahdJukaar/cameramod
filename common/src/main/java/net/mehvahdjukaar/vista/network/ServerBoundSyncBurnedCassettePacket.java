package net.mehvahdjukaar.vista.network;

import net.mehvahdjukaar.moonlight.api.platform.network.Message;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.common.cassette.BurnedCassetteItem;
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
        if (context.getPlayer() instanceof ServerPlayer p) {
            ItemStack stack = p.getItemInHand(hand);
            if (stack.getItem() instanceof BurnedCassetteItem && BurnedCassetteItem.canBeBurnedBy(stack, p)) {
                stack.set(VistaMod.URL_COMPONENT.get(), this.url);
            }
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return CODEC.type();
    }
}
