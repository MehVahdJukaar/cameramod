package net.mehvahdjukaar.vista.mixins.fabric;

import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftInputMixin {

    @Inject(method = "startUseItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"), cancellable = true)
    public void supp$onstartUseItem(CallbackInfo ci) {
        if (ViewFinderController.onPlayerUse()) {
            ci.cancel();
        }

    }

    //fabric attack event only fires for the actual key, controller mods call this directly
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    public void vista$startAttack(CallbackInfoReturnable<Boolean> cir) {
        if (ViewFinderController.onPlayerAttack()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    public void vista$ContinueAttack(boolean leftClick, CallbackInfo ci) {
        if (leftClick && ViewFinderController.onPlayerAttack()) {
            ci.cancel();
        }
    }
}
