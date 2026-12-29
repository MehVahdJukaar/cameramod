package net.mehvahdjukaar.vista.api;

import com.google.common.collect.ImmutableSet;
import net.mehvahdjukaar.vista.common.chunk_tracking.ServerCameraChunkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.ApiStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * Stable public api. Use this class to interact with vista internals
 * If you are using this and some API worthy parts are missing please make a PR instead of mixin into vista
 */
public class VistaApi {

    private static final List<ExtraChunkView> EXTRA_CHUNK_VIEWS = new CopyOnWriteArrayList<>();
    private static final List<Function<ServerLevel, List<FeedViewer>>> FEED_VIEWERS = new CopyOnWriteArrayList<>();

    /**
     * For mods that let players see chunks vanilla chunk tracking doesnt know about
     * Useful for tvs and view finder discovery
     */
    public static void registerExtraChunkView(ExtraChunkView view) {
        EXTRA_CHUNK_VIEWS.add(view);
    }

    /**
     * For anything that shows a live feed, register here so linked cameras chunks will be sent
     */
    public static void registerFeedViewers(Function<ServerLevel, List<FeedViewer>> viewers) {
        FEED_VIEWERS.add(viewers);
    }

    /**
     * True if Vista itself is keeping the chunks around this view finder loaded
     */
    public static boolean isChunkLoadedByVista(GlobalPos viewFinder) {
        return ServerCameraChunkManager.isForceLoaded(viewFinder);
    }

    @ApiStatus.Internal
    public static List<FeedViewer> getFeedViewers(ServerLevel level) {
        List<FeedViewer> found = new ArrayList<>();
        for (var v : FEED_VIEWERS) {
            found.addAll(v.apply(level));
        }
        return found;
    }

    @ApiStatus.Internal
    public static boolean hasExtraChunkViews() {
        return !EXTRA_CHUNK_VIEWS.isEmpty();
    }

    @ApiStatus.Internal
    public static boolean isSeenThroughExtraView(ServerPlayer player, ResourceKey<Level> dimension, int x, int z) {
        for (var v : EXTRA_CHUNK_VIEWS) {
            if (v.canSeeChunk(player, dimension, x, z)) {
                return true;
            }
        }
        return false;
    }

    @ApiStatus.Internal
    public static void notifyUnsentViewFindersChanged(ServerPlayer player, ImmutableSet<GlobalPos> viewFinders,
                                                      int chunkRadius) {
        for (var v : EXTRA_CHUNK_VIEWS) {
            v.onUnsentViewFindersChanged(player, viewFinders, chunkRadius);
        }
    }

    @ApiStatus.Internal
    public static void notifyWatchedViewFindersChanged(ServerPlayer player, ImmutableSet<GlobalPos> viewFinders,
                                                       int chunkRadius) {
        for (var v : EXTRA_CHUNK_VIEWS) {
            v.onWatchedViewFindersChanged(player, viewFinders, chunkRadius);
        }
    }

    public record FeedViewer(BlockPos pos, UUID feedId) {
    }

    public interface ExtraChunkView {
        /**
         * True if the player sees this chunk through something other than their own view distance
         */
        boolean canSeeChunk(ServerPlayer player, ResourceKey<Level> dimension, int x, int z);

        /**
         * Called when the view finders this player sees through tvs change.
         * Gives only the ones Vista has not sent due to them being on another dimension than the player.
         * Send them yourself here
         */
        default void onUnsentViewFindersChanged(ServerPlayer player, ImmutableSet<GlobalPos> viewFinders,
                                                int chunkRadius) {
        }

        /**
         * Same as above but gives all the far away ones
         */
        default void onWatchedViewFindersChanged(ServerPlayer player, ImmutableSet<GlobalPos> viewFinders,
                                                 int chunkRadius) {
        }
    }
}
