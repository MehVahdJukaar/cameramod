package net.mehvahdjukaar.vista.mixins.fabric;

import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//here only cuz of async partices...
@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void vista$skipParticles(LightTexture lightTexture, Camera camera, float partialTick, CallbackInfo ci) {
        if (VistaLevelRenderer.skipsParticles()) {
            ci.cancel();
        }
    }
}
