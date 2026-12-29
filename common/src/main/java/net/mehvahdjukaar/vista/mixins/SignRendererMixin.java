package net.mehvahdjukaar.vista.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.minecraft.client.renderer.blockentity.SignRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SignRenderer.class)
public abstract class SignRendererMixin {

    @ModifyReturnValue(method = "isOutlineVisible", at = @At("RETURN"))
    private static boolean vista$isOutlineVisible(boolean original) {
        //cant use isZooming since darn zoom mods assume zooming = spyglass
        return original || ViewFinderController.isZoomingMainView();
    }

}
