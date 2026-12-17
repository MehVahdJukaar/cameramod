package net.mehvahdjukaar.vista.mixins;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {

    @Shadow
    private static float fogRed;
    @Shadow
    private static float fogGreen;
    @Shadow
    private static float fogBlue;


    @Unique
    @Nullable
    private static Vector3f vista$mainFogColor = null;

    @Inject(method = "setupColor", at = @At("HEAD"), cancellable = true)
    private static void vista$reuseMainFogColor(CallbackInfo ci) {
        //avoids gaussian sampling. hey doign what i can to make this faster. thats what people care about
        if (vista$mainFogColor != null && VistaLevelRenderer.isRenderingMirrorOfMainView()) {
            fogRed = vista$mainFogColor.x;
            fogGreen = vista$mainFogColor.y;
            fogBlue = vista$mainFogColor.z;
            RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0f);
            ci.cancel();
        }
    }


    @Inject(method = "setupColor", at = @At("TAIL"))
    private static void vista$stealMainFogCol(CallbackInfo ci) {
        if (!VistaLevelRenderer.isRenderingExtraView()) {
            vista$mainFogColor = new Vector3f(fogRed, fogGreen, fogBlue);
        }
    }

    @WrapMethod(method = "setupColor")
    private static void vista$setupColor(Camera camera, float partialTicks, ClientLevel level, int renderDistanceChunks,
                                         float bossColorModifier, Operation<Void> original) {
        Camera viewer = VistaLevelRenderer.getMirrorViewer();
        if (viewer == null) {
            original.call(camera, partialTicks, level, renderDistanceChunks, bossColorModifier);
            return;
        }
        //for mod compat. since this is a virtual cam and we dontwant  in block effects and shit. use whatever player has instead
        GameRenderer gr = Minecraft.getInstance().gameRenderer;
        Camera old = gr.mainCamera;
        gr.mainCamera = viewer;
        try {
            original.call(viewer, partialTicks, level, renderDistanceChunks, bossColorModifier);
        } finally {
            gr.mainCamera = old;
        }
    }

    @WrapMethod(method = "setupFog")
    private static void vista$setupFog(Camera camera, FogRenderer.FogMode fogMode, float farPlaneDistance,
                                       boolean shouldCreateFog, float partialTick, Operation<Void> original) {
        Camera viewer = VistaLevelRenderer.getMirrorViewer();
        if (viewer == null) {
            original.call(camera, fogMode, farPlaneDistance, shouldCreateFog, partialTick);
            return;
        }
        GameRenderer gr = Minecraft.getInstance().gameRenderer;
        Camera old = gr.mainCamera;
        gr.mainCamera = viewer;
        try {
            original.call(viewer, fogMode, farPlaneDistance, shouldCreateFog, partialTick);
        } finally {
            gr.mainCamera = old;
        }
    }

}
