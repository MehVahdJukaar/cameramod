package net.mehvahdjukaar.vista.common.sound;

import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvent;

//TODO: make volume depend son both positions from tv and micr
public record QueuedSound(Holder<SoundEvent> sound, float volume, float pitch, long seed) {


    public static final StreamCodec<RegistryFriendlyByteBuf, QueuedSound> STREAM_CODEC = StreamCodec.composite(
            SoundEvent.STREAM_CODEC, QueuedSound::sound,
            ByteBufCodecs.FLOAT, QueuedSound::volume,
            ByteBufCodecs.FLOAT, QueuedSound::pitch,
            ByteBufCodecs.VAR_LONG, QueuedSound::seed,
            QueuedSound::new);
}