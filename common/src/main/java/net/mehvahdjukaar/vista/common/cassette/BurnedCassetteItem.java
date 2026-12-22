package net.mehvahdjukaar.vista.common.cassette;

import net.mehvahdjukaar.moonlight.api.platform.network.NetworkHelper;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.client.ui.WaveGateScreen;
import net.mehvahdjukaar.vista.common.broadcast.VideoContent;
import net.mehvahdjukaar.vista.common.wave_gate.WaveGateBlockEntity;
import net.mehvahdjukaar.vista.network.ServerBoundSyncBurnedCassettePacket;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class BurnedCassetteItem extends Item implements ITvCassette {

    public BurnedCassetteItem(Properties properties) {
        super(properties);
    }

    public static String getUrl(ItemStack stack) {
        return stack.getOrDefault(VistaMod.URL_COMPONENT.get(), "");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!getUrl(stack).isEmpty() || !WaveGateBlockEntity.canBeEditedBy(player)) {
            return InteractionResultHolder.pass(stack);
        }

        if (level.isClientSide) {
            WaveGateScreen.openOneShot(
                    url -> NetworkHelper.sendToServer(new ServerBoundSyncBurnedCassettePacket(hand, url)));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);

        if (!getUrl(stack).isEmpty()) {
            tooltipComponents.add(Component.translatable("tooltip.vista.burned_cassette.burned").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public int getAnalogSignalStrengthInTv(ItemStack stack) {
        return 15;
    }

    @Override
    public VideoContent getVideoContent(ItemStack stack) {
        String url = getUrl(stack);
        if (url.isEmpty()) return VideoContent.NOISE;
        return new VideoContent.Url(url);
    }
}
