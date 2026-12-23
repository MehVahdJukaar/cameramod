package net.mehvahdjukaar.vista.client.video_source;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.vista.api.client.IVideoSource;
import net.mehvahdjukaar.vista.api.client.ScreenFit;
import net.mehvahdjukaar.vista.api.client.TvScreenContext;
import net.mehvahdjukaar.vista.client.ui.picture_tape.PictureTapeRenderers;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeContent;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class PictureTapeVideoSource implements IVideoSource {

    private final List<ItemStack> pictures;
    private final int playSpeed;
    private ItemStack shownPicture = ItemStack.EMPTY;

    public PictureTapeVideoSource(PictureTapeContent content) {
        this.pictures = content.pictures().toList();
        this.playSpeed = Math.max(1, content.playbackSpeed());
    }

    @Override
    public @NotNull VertexConsumer getScreenVertexConsumer(TvScreenContext ctx) {

        if (pictures.isEmpty()) {
            this.shownPicture = ItemStack.EMPTY;
            return ctx.getNoise();
        }
        int index = (ctx.tv().getPlaybackTicks() / playSpeed) % pictures.size();
        this.shownPicture = pictures.get(index);
        ResourceLocation texture = PictureTapeRenderers.getFrameTexture(shownPicture);
        if (texture == null) {
            return ctx.getNoise();
        }
        return ctx.getTexture(texture);
    }

    @Override
    public ScreenFit getScreenFit() {
        if (shownPicture.isEmpty()) return ScreenFit.FILL;
        return new ScreenFit(ClientConfigs.PICTURE_TAPE_SCALING_MODE.get(),
                PictureTapeRenderers.getFrameAspectRatio(shownPicture));
    }
}
