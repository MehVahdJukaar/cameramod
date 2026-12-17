package net.mehvahdjukaar.vista.mixins;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.mehvahdjukaar.vista.client.renderer.OcclusionChecker;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {

    @Definition(id = "fov", field = "Lnet/minecraft/client/renderer/GameRenderer;fov:F")
    @Expression("this.fov < 0.1")
    @ModifyExpressionValue(method = "tickFov", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean vista$uncapFOV(boolean original) {
        if (!original) {
            return false;
        }
        return !ViewFinderController.isActive();
    }

    @Inject(method = "loadEffect", at = @At("HEAD"), cancellable = true)
    public void vista$blockNewEffects(ResourceLocation resourceLocation, CallbackInfo ci) {
        if (VistaLevelRenderer.isRenderingVistaPass()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;prepareCullFrustum(Lnet/minecraft/world/phys/Vec3;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V",
            shift = At.Shift.AFTER))
    private void vista$captureFrustum(DeltaTracker deltaTracker, CallbackInfo ci) {
        OcclusionChecker.setMainFrustum(Minecraft.getInstance().levelRenderer.cullingFrustum);
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;last()Lcom/mojang/blaze3d/vertex/PoseStack$Pose;"))
    private void vista$captureBobEyeOffset(DeltaTracker deltaTracker, CallbackInfo ci,
                                           @Local Camera camera, @Local PoseStack poseStack) {
        VistaLevelRenderer.captureMainBobEyeOffset(camera, poseStack.last().pose());
    }

}
