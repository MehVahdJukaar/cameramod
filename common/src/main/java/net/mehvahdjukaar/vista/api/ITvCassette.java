package net.mehvahdjukaar.vista.api;

import net.minecraft.world.item.ItemStack;

/**
 * Implement on an item to let it be played by tvs
 */
public interface ITvCassette {

    int getAnalogSignalStrengthInTv(ItemStack stack);

    VideoContent getVideoContent(ItemStack stack);
}
