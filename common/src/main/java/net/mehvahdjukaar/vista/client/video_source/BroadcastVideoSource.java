package net.mehvahdjukaar.vista.client.video_source;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mehvahdjukaar.vista.api.ITvAccess;
import net.mehvahdjukaar.vista.api.client.IVideoSource;
import net.mehvahdjukaar.vista.api.client.TvScreenContext;
import net.mehvahdjukaar.vista.common.broadcast.BroadcastManager;
import net.mehvahdjukaar.vista.common.cassette.IBroadcastSource;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class BroadcastVideoSource implements IVideoSource {

    private final UUID uuid;
    //remembered so a feed that went away or got swapped still gets its audio stopped
    @Nullable
    private IVideoSource lastSource;

    public BroadcastVideoSource(UUID uuid) {
        this.uuid = uuid;
    }

    public UUID uuid() {
        return uuid;
    }

    @Override
    public @NotNull VertexConsumer getScreenVertexConsumer(TvScreenContext ctx) {
        IVideoSource source = getBroadcastContent();
        if (source != null) {
            return source.getScreenVertexConsumer(ctx);
        }
        return ctx.getNoise();
    }

    @Override
    public void updateAudio(ITvAccess tv, boolean playing) {
        IVideoSource source = getBroadcastContent();
        if (lastSource != null && lastSource != source) lastSource.updateAudio(tv, false);
        this.lastSource = source;
        if (source != null) source.updateAudio(tv, playing);
    }

    @Override
    public boolean isPlayingMusic(ITvAccess tv) {
        return lastSource != null && lastSource.isPlayingMusic(tv);
    }

    @Override
    public float getLoudness(ITvAccess tv) {
        if (lastSource == null) return 0;
        return lastSource.getLoudness(tv);
    }

    @Nullable
    private IVideoSource getBroadcastContent() {
        Level level = Minecraft.getInstance().level;
        BroadcastManager manager = BroadcastManager.getInstance(level);
        IBroadcastSource broadcast = manager.getBroadcast(uuid, true);
        if (broadcast == null) return null;
        return broadcast.getBroadcastVideo();
    }
}
