package net.mehvahdjukaar.vista.mixins.neoforge;

import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Predicate;

//here only cuz of async partices...
@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {

    @Inject(method = "render(Lnet/minecraft/client/renderer/LightTexture;Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/culling/Frustum;Ljava/util/function/Predicate;)V",
            at = @At("HEAD"), cancellable = true)
    private void vista$skipParticles(LightTexture lightTexture, Camera camera, float partialTick, Frustum frustum,
                                            Predicate<ParticleRenderType> renderTypePredicate, CallbackInfo ci) {
        if (VistaLevelRenderer.skipsParticles()) ci.cancel();
    }
}
