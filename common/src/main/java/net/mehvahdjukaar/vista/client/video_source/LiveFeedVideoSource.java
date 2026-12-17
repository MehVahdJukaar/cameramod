package net.mehvahdjukaar.vista.client.video_source;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.moonlight.api.set.BlocksColorAPI;
import net.mehvahdjukaar.moonlight.api.util.Utils;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.client.CrtOverlay;
import net.mehvahdjukaar.vista.client.VistaRenderTypes;
import net.mehvahdjukaar.vista.client.textures.TvScreenVertexConsumers;
import net.mehvahdjukaar.vista.client.textures.perspective.LiveFeedTexture;
import net.mehvahdjukaar.vista.client.textures.perspective.LiveFeedTexturesManager;
import net.mehvahdjukaar.vista.common.tv.IntAnimationState;
import net.mehvahdjukaar.vista.common.tv.TVBlockEntity;
import net.mehvahdjukaar.vista.common.view_finder.ViewFinderBlockEntity;
import net.mehvahdjukaar.vista.integration.CompatHandler;
import net.mehvahdjukaar.vista.integration.supplementaries.SuppCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class LiveFeedVideoSource implements IVideoSource {

    private final ViewFinderBlockEntity viewFinder;
    private LiveFeedTexturesManager.Handle textureHandle;
    private Vec2i lastScreenSize = Vec2i.ZERO;
    private ResourceLocation postShader = null;

    public LiveFeedVideoSource(ViewFinderBlockEntity viewFinder) {
        this.viewFinder = viewFinder;
    }

    public void onItemChanged() {
        ItemStack filterItem = viewFinder.getDisplayedItem();
        this.postShader = null;
        if (filterItem.isEmpty()) {
            return;
        }
        Item item = filterItem.getItem();
        DyeColor color = BlocksColorAPI.getColor(item);
        ResourceLocation lensShader = VistaMod.res("shaders/post/" + Utils.getID(item).getPath() + ".json");
        if (filterItem.is(VistaMod.VIEW_FINDER_LENSES_TAG) &&
                Minecraft.getInstance().getResourceManager().getResource(lensShader).isPresent()) {
            this.postShader = lensShader;
        } else if (color != null) {
            this.postShader = VistaRenderTypes.getColoredShader(color);
        } else if (CompatHandler.SUPPLEMENTARIES) {
            this.postShader = SuppCompat.getShaderForItem(filterItem.getItem());
        }
    }

    @Nullable
    public ResourceLocation getPostShader() {
        return postShader;
    }

    @Override
    public @NotNull VertexConsumer getVideoFrameBuilder(
            TVBlockEntity tv, float partialTick, MultiBufferSource buffer, boolean shouldUpdate,
            Vec2i screenSize, Vec2i pixelEffectRes,
            int videoAnimationTick, boolean paused,
            IntAnimationState switchAnim, IntAnimationState staticAnim,
            boolean showsTime) {

        if (textureHandle == null || !lastScreenSize.equals(screenSize)) {
            this.textureHandle = LiveFeedTexturesManager.createHandle(
                    viewFinder.getBroadcastUUID(), screenSize);
            this.lastScreenSize = screenSize;
        }
        LiveFeedTexture tex = textureHandle.getTexture(postShader, shouldUpdate, showsTime);

        VertexConsumer vc = null;
        if (tex != null && tex.hasRendered()) {
            CrtOverlay overlay = tex.getOverlay(paused);
            ResourceLocation textureLocation = tex.getTextureLocation();
            vc = TvScreenVertexConsumers.getSingleTextureVC(buffer, textureLocation,
                    overlay, pixelEffectRes, switchAnim, staticAnim);
        }
        if (vc == null) {
            vc = TvScreenVertexConsumers.getNoiseVC(buffer, pixelEffectRes, switchAnim);
        }
        return vc;
    }

}
