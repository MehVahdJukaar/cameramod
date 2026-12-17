package net.mehvahdjukaar.vista.integration.quark;

import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.api.client.ViewFinderLens;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;


public class QuarkLens extends ViewFinderLens {
    private static final ResourceLocation DIRTY_GLASS_PANE = ResourceLocation.fromNamespaceAndPath("quark", "dirty_glass_pane");
    private static final ResourceLocation RETRO_SHADER = VistaMod.res("shaders/post/ntsc_codec.json");

    @Override
    public boolean isFor(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(DIRTY_GLASS_PANE);
    }

    @Override
    public ResourceLocation getPostShader(ItemStack stack) {
        return RETRO_SHADER;
    }
}
