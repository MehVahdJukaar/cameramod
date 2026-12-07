package net.mehvahdjukaar.vista.client.ui.picture_tape;

import com.mojang.blaze3d.platform.Lighting;
import net.mehvahdjukaar.moonlight.api.client.texture_renderer.DynamicTextureRenderer;
import net.mehvahdjukaar.moonlight.api.client.texture_renderer.RenderableDynamicTexture;
import net.mehvahdjukaar.vista.VistaMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

public class BannerTapeEntryRenderer implements TapeEntryRenderer {

    private static final int TEXTURE_SIZE = 128;

    @Override
    public boolean matches(ItemStack stack) {
        return stack.getItem() instanceof BannerItem;
    }

    @Override
    @Nullable
    public ResourceLocation getTexture(ItemStack stack) {
        DyeColor color = ((BannerItem) stack.getItem()).getColor();
        BannerPatternLayers patterns = stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
        ResourceLocation id = VistaMod.res("banner/" + Integer.toHexString(Objects.hash(color, patterns)));
        RenderableDynamicTexture texture = DynamicTextureRenderer.requestTexture(id, TEXTURE_SIZE,
                t -> drawBanner(t, color, patterns), false);
        return texture == null ? null : texture.getTextureLocation();
    }

    private static void drawBanner(RenderableDynamicTexture texture, DyeColor color, BannerPatternLayers patterns) {
        Minecraft mc = Minecraft.getInstance();
        ModelPart flag = mc.getEntityModels().bakeLayer(ModelLayers.BANNER).getChild("flag");
        DynamicTextureRenderer.drawAsInGUI(texture, g -> {
            Lighting.setupForFlatItems();
            var pose = g.pose();
            pose.translate(8, 8, 0);
            float scale = 16 / 2.5f;
            pose.scale(scale, scale, -scale);
            pose.translate(0, 0.75f, 0);
            flag.xRot = 0;
            flag.y = -32;
            BannerRenderer.renderPatterns(pose, g.bufferSource(), 15728880, OverlayTexture.NO_OVERLAY,
                    flag, ModelBakery.BANNER_BASE, true, color, patterns);
        });
    }
}
