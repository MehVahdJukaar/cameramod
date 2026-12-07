package net.mehvahdjukaar.vista.integration.haunted_harvest;

import net.mehvahdjukaar.hauntedharvest.items.components.PumpkinCarvingData;
import net.mehvahdjukaar.hauntedharvest.reg.ModRegistry;
import net.mehvahdjukaar.moonlight.api.platform.PlatHelper;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeEntries;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class HauntedHarvestCompat {

    public static void init() {
        PictureTapeEntries.register(HauntedHarvestCompat::isCarvedPumpkin);

        if (PlatHelper.getPhysicalSide().isClient()) {
            HauntedHarvestCompatClient.init();
        }
    }

    public static boolean isCarvedPumpkin(ItemStack stack) {
        return getCarving(stack) != null;
    }

    @Nullable
    public static PumpkinCarvingData getCarving(ItemStack stack) {
        PumpkinCarvingData data = stack.get(ModRegistry.PUMPKIN_CARVING.get());
        return data == null || data.isEmpty() ? null : data;
    }
}
