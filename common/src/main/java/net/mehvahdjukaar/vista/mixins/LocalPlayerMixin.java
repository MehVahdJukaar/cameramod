package net.mehvahdjukaar.vista.mixins;

import com.mojang.authlib.GameProfile;
import net.mehvahdjukaar.vista.VistaModClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin extends AbstractClientPlayer {

    protected LocalPlayerMixin(ClientLevel clientLevel, GameProfile gameProfile) {
        super(clientLevel, gameProfile);
    }

    //runs AFTER since events will run there so must run after them
    @Inject(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/tutorial/Tutorial;onInput(Lnet/minecraft/client/player/Input;)V"))
    public void vista$preventMovementWhileControlling(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        VistaModClient.modifyInputUpdate(player.input, player);
    }
}