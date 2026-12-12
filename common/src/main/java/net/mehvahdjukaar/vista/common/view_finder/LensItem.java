package net.mehvahdjukaar.vista.common.view_finder;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

public class LensItem extends Item {

    @Nullable
    private final ResourceLocation postShader;
    private final ResourceLocation texture;

    public LensItem(Properties properties, @Nullable ResourceLocation postShader, ResourceLocation texture) {
        super(properties);
        this.postShader = postShader;
        this.texture = texture;
    }

    @Nullable
    public ResourceLocation getPostShader() {
        return postShader;
    }

    public ResourceLocation getTexture() {
        return texture;
    }

}
