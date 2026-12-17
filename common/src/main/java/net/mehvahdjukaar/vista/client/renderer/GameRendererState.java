package net.mehvahdjukaar.vista.client.renderer;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;

public record GameRendererState(
        RenderTarget mainTarget,
        Camera mainCamera,
        float renderDistance,
        PostChain postEffect,
        boolean effectActive) {

    public static GameRendererState capture(Minecraft mc) {
        GameRenderer gr = mc.gameRenderer;
        return new GameRendererState(mc.getMainRenderTarget(), gr.mainCamera, gr.renderDistance,
                gr.postEffect, gr.effectActive);
    }

    public void restore(Minecraft mc) {
        GameRenderer gr = mc.gameRenderer;
        mc.mainRenderTarget = mainTarget;
        gr.mainCamera = mainCamera;

        gr.renderDistance = renderDistance;
        gr.postEffect = postEffect;
        gr.effectActive = effectActive;
    }
}