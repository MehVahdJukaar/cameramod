package net.mehvahdjukaar.vista.mixins.compat;

import dev.ryanhcode.sable.companion.SableCompanion;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//sable bug: its shouldRender hook returns true for noCulling entities before vanilla checks distance!!! so many far away entities could render and cause peformance issues!
@Mixin(value = EntityRenderer.class, priority = 900)
public class HackFixSableNoCullingDistanceMixin {

    @Shadow
    @Final
    protected EntityRenderDispatcher entityRenderDispatcher;

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void vista$fixDarnSableBug(Entity entity, Frustum frustum, double camX, double camY, double camZ,
                                       CallbackInfoReturnable<Boolean> cir) {
        if (!entity.noCulling || VistaLevelRenderer.isOtherModCamera(entityRenderDispatcher.camera)) return;
        //these have plot coords, always far
        if (SableCompanion.INSTANCE.isInPlotGrid(entity.level(), entity.blockPosition())) return;

        if (!entity.shouldRender(camX, camY, camZ)) cir.setReturnValue(false);
    }
}
