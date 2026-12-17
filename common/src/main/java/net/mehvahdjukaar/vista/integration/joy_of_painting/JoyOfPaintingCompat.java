package net.mehvahdjukaar.vista.integration.joy_of_painting;

import net.mehvahdjukaar.moonlight.api.platform.PlatHelper;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeEntries;
import net.minecraft.world.item.ItemStack;
import xerca.xercapaint.item.ItemCanvas;
import xerca.xercapaint.item.Items;

public class JoyOfPaintingCompat {

    public static void init() {
        PictureTapeEntries.register(JoyOfPaintingCompat::isCanvas);

        if (PlatHelper.getPhysicalSide().isClient()) {
            JoyOfPaintingCompatClient.init();
        }
    }

    public static boolean isCanvas(ItemStack stack) {
        return stack.getItem() instanceof ItemCanvas && stack.has(Items.CANVAS_PIXELS);
    }
}
