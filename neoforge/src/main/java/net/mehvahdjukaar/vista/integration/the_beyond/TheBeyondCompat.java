package net.mehvahdjukaar.vista.integration.the_beyond;

import com.thebeyond.common.item.components.Components;
import com.thebeyond.common.registry.BeyondComponents;
import net.mehvahdjukaar.moonlight.api.platform.PlatHelper;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeEntries;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class TheBeyondCompat {

    public static void init() {
        PictureTapeEntries.register(stack -> getPixels(stack) != null);

        if (PlatHelper.getPhysicalSide().isClient()) {
            TheBeyondCompatClient.init();
        }
    }

    @Nullable
    public static Components.SnapshotPixelsComponent getPixels(ItemStack stack) {
        var pixels = stack.get(BeyondComponents.SNAPSHOT_PIXELS.get());
        return pixels == null || !pixels.isRenderable() ? null : pixels;
    }

}
