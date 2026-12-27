package net.mehvahdjukaar.vista.common.tv;

import net.mehvahdjukaar.candlelight.api.VirtualOverride;
import net.mehvahdjukaar.moonlight.api.platform.PlatHelper;
import net.mehvahdjukaar.vista.configs.CommonConfigs;
import net.mehvahdjukaar.vista.integration.CompatHandler;
import net.mehvahdjukaar.vista.integration.refurbished_furniture.RefurbishedFurnitureCompatClient;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

public class TVItem extends BlockItem {

    public TVItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        addRequiresPowerTooltip(lines);
        super.appendHoverText(stack, context, lines, flag);
    }

    public static void addRequiresPowerTooltip(List<Component> lines) {
        if (!CommonConfigs.doesTvNeedExternalPower() || PlatHelper.getPhysicalSide().isServer()) return;

        if (CommonConfigs.isTvElectricityEnabled()) {
            RefurbishedFurnitureCompatClient.addRequiresPowerTooltip(lines);
            return;
        }
        MutableComponent power = Component.translatable("tooltip.vista.requires_power.power");
        if (CommonConfigs.doesTvConsumeForgeEnergy()) {
            power = Component.literal(CommonConfigs.TV_ENERGY_CONSUMPTION_RATE.get() + " FE/t");
        }

        if (CompatHandler.CREATE) {
            //same as create STANDARD_CREATE palette
            lines.add(Component.translatable("tooltip.vista.requires_power", power.withColor(0xF1DD79)).withColor(0xC9974C));
        } else {
            lines.add(Component.translatable("tooltip.vista.requires_power", power)
                    .withStyle(ChatFormatting.GRAY).withStyle(ChatFormatting.ITALIC));
        }
    }

    @VirtualOverride("neoforge")
    public boolean isEnderMask(ItemStack stack, Player player, EnderMan enderMan) {
        return true;
    }
}
