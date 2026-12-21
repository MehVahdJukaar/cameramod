package net.mehvahdjukaar.vista.mixins;

import net.mehvahdjukaar.vista.common.sound.SoundPacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//TODO: take care of client only sounds
@Mixin(PlayerList.class)
public class PlayerListMixin {

    @Inject(method = "broadcast", at = @At("HEAD"))
    private void vista$broadcast(@Nullable Player except, double x, double y, double z, double radius,
                                 ResourceKey<Level> dimension, Packet<?> packet, CallbackInfo ci) {
        SoundPacketListener.onBroadcast(x, y, z, radius, dimension, packet);
    }

}
