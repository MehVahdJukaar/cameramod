package net.mehvahdjukaar.vista.client.video_source;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.api.ITvAccess;
import net.mehvahdjukaar.vista.api.client.IVideoSource;
import net.mehvahdjukaar.vista.api.client.TvScreenContext;
import net.mehvahdjukaar.vista.common.cassette.CassetteTape;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public class CassetteTapeVideoSource implements IVideoSource {

    private final @NotNull Holder<CassetteTape> tape;

    private int lastSoundLoop = -1;

    public CassetteTapeVideoSource(Holder<CassetteTape> cassette) {
        this.tape = cassette;

    }

    @Override
    public void updateAudio(ITvAccess tv, boolean playing) {
        if (!playing) {
            lastSoundLoop = -1;
            return;
        }
        int duration = Math.max(1, tape.value().soundDuration().orElse(VistaMod.STATIC_SOUND_DURATION));
        int loop = tv.getPlaybackTicks() / duration;
        if (loop == lastSoundLoop) return;
        lastSoundLoop = loop;
        SoundEvent sound = tape.value().soundEvent().map(Holder::value).orElseGet(VistaMod.TV_STATIC_SOUND);
        Vec3 pos = tv.getSpeakerSourcePos();
        tv.getTvLevel().playLocalSound(pos.x, pos.y, pos.z, sound, SoundSource.BLOCKS, 1, 1, false);
    }

    //static noise isnt music
    @Override
    public boolean isPlayingMusic(ITvAccess tv) {
        return tape.value().soundEvent().filter(sound -> sound.value() != VistaMod.TV_STATIC_SOUND.get()).isPresent();
    }

    @Override
    public float getLoudness(ITvAccess tv) {
        if (isPlayingMusic(tv)) {
            return 0.6f;
        }
        return 0.2f;
    }

    @Override
    public @NotNull VertexConsumer getScreenVertexConsumer(TvScreenContext ctx) {
        return ctx.getAnimation(tape.value().assetId());
    }
}
