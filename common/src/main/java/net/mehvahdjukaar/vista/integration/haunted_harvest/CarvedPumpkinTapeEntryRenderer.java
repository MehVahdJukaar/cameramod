package net.mehvahdjukaar.vista.integration.haunted_harvest;

import net.mehvahdjukaar.hauntedharvest.client.CarvingManager;
import net.mehvahdjukaar.hauntedharvest.items.components.PumpkinCarvingData;
import net.mehvahdjukaar.vista.client.ui.picture_tape.TapeEntryRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class CarvedPumpkinTapeEntryRenderer implements TapeEntryRenderer {

    @Override
    public boolean matches(ItemStack stack) {
        return HauntedHarvestCompat.isCarvedPumpkin(stack);
    }

    @Override
    @Nullable
    public ResourceLocation getTexture(ItemStack stack) {
        PumpkinCarvingData data = HauntedHarvestCompat.getCarving(stack);
        if (data == null) return null;
        return CarvingManager.getInstance(data).getTextureLocation();
    }
}
