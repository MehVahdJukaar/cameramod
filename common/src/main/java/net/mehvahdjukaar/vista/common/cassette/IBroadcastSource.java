package net.mehvahdjukaar.vista.common.cassette;

import net.mehvahdjukaar.vista.client.video_source.IVideoSource;
import net.mehvahdjukaar.vista.common.broadcast.BroadcastManager;
import net.mehvahdjukaar.vista.common.broadcast.IBroadcastLocation;
import net.mehvahdjukaar.vista.common.cable.CableChannel;
import net.mehvahdjukaar.vista.common.cable.ICableSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public interface IBroadcastSource extends ICableSource {

    @Override
    default void addChannels(List<CableChannel> channels) {
        channels.add(CableChannel.live(this.getBroadcastUUID()));
    }

    default void ensureLinked(Level level, IBroadcastLocation location) {
        if (level instanceof ServerLevel sl) {
            whenBroadcastDataAvailable(sl, () -> BroadcastManager.getInstance(sl)
                    .linkFeed(this.getBroadcastUUID(), location));
        }
    }

    default void removeLink(Level level) {
        if (level instanceof ServerLevel sl) {
            whenBroadcastDataAvailable(sl, () -> BroadcastManager.getInstance(sl)
                    .unlinkFeed(this.getBroadcastUUID()));
        }
    }

    //sable loads sub levels inside the ServerLevel constructor, before the overworld exists. tell() not execute(), that one would just run it inline
    private static void whenBroadcastDataAvailable(ServerLevel level, Runnable task) {
        MinecraftServer server = level.getServer();
        if (server.overworld() == null) {
            server.tell(new TickTask(server.getTickCount(), task));
        } else {
            task.run();
        }
    }

    UUID getBroadcastUUID();

    @Nullable IVideoSource getBroadcastVideo();

}
