package net.mehvahdjukaar.vista.common.cassette;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.mehvahdjukaar.moonlight.api.util.math.ColorUtils;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ExtraCodecs;

import java.util.Optional;

public record CassetteTape(ResourceLocation assetId, int color, Optional<Holder<SoundEvent>> soundEvent,
                           Optional<Integer> soundDuration, int comparatorOutput) {

    public static final Codec<CassetteTape> DIRECT_CODEC = RecordCodecBuilder.<CassetteTape>create((instance) -> instance.group(
                    ResourceLocation.CODEC.fieldOf("asset_id").forGetter(CassetteTape::assetId),
                    ColorUtils.CODEC.fieldOf("color").forGetter(CassetteTape::color),
                    SoundEvent.CODEC.optionalFieldOf("sound").forGetter(CassetteTape::soundEvent),
                    ExtraCodecs.POSITIVE_INT.optionalFieldOf("sound_duration").forGetter(CassetteTape::soundDuration),
                    ExtraCodecs.intRange(0, 15).optionalFieldOf("comparator_output", 1).forGetter(CassetteTape::comparatorOutput)
            ).apply(instance, CassetteTape::new))
            .validate(obj -> {
                if (obj.soundEvent.isPresent() && !obj.soundDuration.isPresent()) {
                    return DataResult.error(() -> "Cassette tapes with sound events must have a sound duration");
                }
                return DataResult.success(obj);
            });


    public static final StreamCodec<RegistryFriendlyByteBuf, CassetteTape> DIRECT_STREAM_CODEC =
            StreamCodec.composite(ResourceLocation.STREAM_CODEC, CassetteTape::assetId,
                    ByteBufCodecs.VAR_INT, CassetteTape::color,
                    ByteBufCodecs.optional(SoundEvent.STREAM_CODEC), CassetteTape::soundEvent,
                    ByteBufCodecs.optional(ByteBufCodecs.VAR_INT), CassetteTape::soundDuration,
                    ByteBufCodecs.VAR_INT, CassetteTape::comparatorOutput,
                    CassetteTape::new);
}
