package net.mehvahdjukaar.vista.integration.the_beyond;

import com.thebeyond.client.renderer.blockentities.SnapshotTextures;
import com.thebeyond.common.camera.Grades;
import net.mehvahdjukaar.vista.client.ui.picture_tape.TapeEntryRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class SnapshotTapeEntryRenderer implements TapeEntryRenderer {

    @Override
    public boolean matches(ItemStack stack) {
        return TheBeyondCompat.getPixels(stack) != null;
    }

    @Override
    @Nullable
    public ResourceLocation getTexture(ItemStack stack) {
        var pixels = TheBeyondCompat.getPixels(stack);
        if (pixels == null) return null;
        return SnapshotTextures.get(pixels, Grades.NONE);
    }

    @Override
    public float getAspectRatio(ItemStack stack) {
        var pixels = TheBeyondCompat.getPixels(stack);
        return pixels == null ? 1 : pixels.width() / (float) pixels.height();
    }
}
