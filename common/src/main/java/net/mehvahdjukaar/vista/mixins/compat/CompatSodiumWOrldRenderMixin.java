package net.mehvahdjukaar.vista.mixins.compat;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.trigger.CameraMovement;
import net.caffeinemc.mods.sodium.client.render.viewport.Viewport;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import net.minecraft.client.Camera;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

//avoids recomputing translucency sort for feeds
@Pseudo
@Mixin(value = SodiumWorldRenderer.class, remap = false)
public class CompatSodiumWOrldRenderMixin {

    @Shadow
    private Vector3d lastCameraPos;

    @WrapMethod(method = "setupTerrain")
    private void vista$setupTerrain(Camera camera, Viewport viewport, boolean spectator, boolean updateChunksImmediately,
                                    Operation<Void> original) {
        Vector3d mainPos = this.lastCameraPos;
        original.call(camera, viewport, spectator, updateChunksImmediately);

        if (mainPos != null && VistaLevelRenderer.isRenderingMirrorReflection()) {
            this.lastCameraPos = mainPos;
        }
    }

    @ModifyArg(method = "setupTerrain", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/RenderSectionManager;prepareFrame(Lorg/joml/Vector3dc;)V"))
    private Vector3dc vista$sortForMainCamera(Vector3dc pos) {
        if (lastCameraPos != null && VistaLevelRenderer.isRenderingMirrorReflection()) {
            return lastCameraPos;
        }
        return pos;
    }

    @WrapWithCondition(method = "setupTerrain", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/RenderSectionManager;processGFNIMovement(Lnet/caffeinemc/mods/sodium/client/render/chunk/translucent_sorting/trigger/CameraMovement;)V"))
    private boolean vista$skipTranslucencySort(RenderSectionManager instance, CameraMovement movement) {
        return !VistaLevelRenderer.isRenderingMirrorReflection();
    }
}
