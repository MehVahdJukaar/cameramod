package net.mehvahdjukaar.vista.common.cassette;

import net.mehvahdjukaar.vista.common.broadcast.VideoContent;
import net.minecraft.world.item.ItemStack;

public interface ITvCassette {

    int getAnalogSignalStrengthInTv(ItemStack stack);

    VideoContent getVideoContent(ItemStack stack);
}
