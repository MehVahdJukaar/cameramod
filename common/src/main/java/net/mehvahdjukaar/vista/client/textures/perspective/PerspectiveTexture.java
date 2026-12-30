package net.mehvahdjukaar.vista.client.textures.perspective;

import net.mehvahdjukaar.moonlight.api.client.texture_renderer.RenderableDynamicTexture;
import net.mehvahdjukaar.vista.api.client.VistaPass;
import net.mehvahdjukaar.vista.client.renderer.LevelRendererFrustumState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public abstract class PerspectiveTexture extends RenderableDynamicTexture {

    private final UUID associatedUUID;
    private final LevelRendererFrustumState rendererState = new LevelRendererFrustumState();

    protected PerspectiveTexture(ResourceLocation res, int width, int height, UUID id) {
        super(res, width, height, t -> {
        });
        //always draw ourselves by the sheduler instead of by the texture tick. rip ugly lambda
        this.setUpdateNextTick(false);
        this.associatedUUID = id;
    }

    public void applyPostChain() {
        GameRenderer gr = Minecraft.getInstance().gameRenderer;
        gr.postEffect = null;

        gr.effectActive = false;
    }

    public VistaPass.Kind getPassKind() {
        return VistaPass.Kind.OTHER;
    }

    public LevelRendererFrustumState getRendererState() {
        return rendererState;
    }

    public UUID getAssociatedUUID() {
        return associatedUUID;
    }
}
