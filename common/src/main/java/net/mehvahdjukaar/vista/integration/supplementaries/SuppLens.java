package net.mehvahdjukaar.vista.integration.supplementaries;

import net.mehvahdjukaar.vista.api.client.ViewFinderLens;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;


public class SuppLens extends ViewFinderLens {

    @Override
    public boolean isFor(ItemStack stack) {
        return SuppCompatClient.getShaderForItem(stack.getItem()) != null;
    }

    @Override
    public ResourceLocation getPostShader(ItemStack stack) {
        return SuppCompatClient.getShaderForItem(stack.getItem());
    }
}
