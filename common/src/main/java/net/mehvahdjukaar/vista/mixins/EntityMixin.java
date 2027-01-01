package net.mehvahdjukaar.vista.mixins;

import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {

    //not in MouseHandler because controller mods call turn themselves
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void vista$turnViewFinder(double yRot, double xRot, CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player && ViewFinderController.onPlayerRotated(yRot, xRot)) {
            ci.cancel();
        }
    }
}