package net.mehvahdjukaar.vista.common.cable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.mehvahdjukaar.vista.common.broadcast.VideoContent;
import net.minecraft.core.UUIDUtil;

import java.util.UUID;

public record CableChannel(UUID id, VideoContent content) {

    public static final Codec<CableChannel> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(CableChannel::id),
            VideoContent.CODEC.fieldOf("content").forGetter(CableChannel::content)
    ).apply(i, CableChannel::new));

    public static CableChannel live(UUID id) {
        return new CableChannel(id, new VideoContent.Live(id));
    }
}