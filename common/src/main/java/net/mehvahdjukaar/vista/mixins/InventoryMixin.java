package net.mehvahdjukaar.vista.mixins;

import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Inventory.class)
public abstract class InventoryMixin {

    @Inject(method = "swapPaint", at = @At("HEAD"), cancellable = true)
    private void vista$zoomViewFinder(double direction, CallbackInfo ci) {
        if (ViewFinderController.onMouseScrolled(direction)) {
            ci.cancel();
        }
    }
}
