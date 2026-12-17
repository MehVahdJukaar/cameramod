package net.mehvahdjukaar.vista.integration.supplementaries;

import net.mehvahdjukaar.moonlight.api.platform.PlatHelper;
import net.mehvahdjukaar.supplementaries.common.items.BlackboardItem;
import net.mehvahdjukaar.supplementaries.common.items.components.BlackboardData;
import net.mehvahdjukaar.supplementaries.common.utils.MiscUtils;
import net.mehvahdjukaar.supplementaries.reg.ModComponents;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeEntries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class SuppCompat {

    public static void init() {
        PictureTapeEntries.register(SuppCompat::isDrawnBlackboard);

        if (PlatHelper.getPhysicalSide().isClient()) {
            SuppCompatClient.init();
        }
    }

    public static boolean isDrawnBlackboard(ItemStack stack) {
        return getBlackboardData(stack) != null;
    }

    @Nullable
    public static BlackboardData getBlackboardData(ItemStack stack) {
        if (!(stack.getItem() instanceof BlackboardItem)) return null;
        BlackboardData data = stack.get(ModComponents.BLACKBOARD.get());
        return data == null || data.isEmpty() ? null : data;
    }

    public static boolean isFunny() {
        return MiscUtils.getFestivity().isAprilsFool();
    }
}
