package net.mehvahdjukaar.vista.common.chunk_tracking;

import com.google.common.collect.ImmutableSet;
import net.mehvahdjukaar.moonlight.api.integration.SableCompat;
import net.mehvahdjukaar.moonlight.api.platform.PlatHelper;
import net.mehvahdjukaar.moonlight.api.platform.network.NetworkHelper;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.api.VistaApi;
import net.mehvahdjukaar.vista.common.broadcast.BroadcastManager;
import net.mehvahdjukaar.vista.common.broadcast.IBroadcastLocation;
import net.mehvahdjukaar.vista.common.broadcast.LevelBEBroadcastLocation;
import net.mehvahdjukaar.vista.common.sound.SoundPacketListener;
import net.mehvahdjukaar.vista.common.tv.TVBlockEntity;
import net.mehvahdjukaar.vista.configs.CommonConfigs;
import net.mehvahdjukaar.vista.integration.sable.VistaSableCompat;
import net.mehvahdjukaar.vista.network.ClientBoundSyncExtraChunksPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.BiPredicate;

public class ServerCameraChunkManager {

    private static final int SCAN_INTERVAL = 40;
    private static final int SEND_INTERVAL = 5;
    private static final int MAX_TV_CHAIN_DEPTH = 2;
    private static final int CHAINED_TV_SCAN_RADIUS = 4;

    private static final TicketType<ChunkPos> VIEW_FINDER_TICKET =
            TicketType.create("vista_view_finder", Comparator.comparingLong(ChunkPos::toLong));
    private static final int ENTITY_TICKING_TICKET_RADIUS = 2;

    private static final Map<ResourceKey<Level>, Set<TVBlockEntity>> loadedTvsByDimension = new HashMap<>();
    private static final Map<GlobalPos, Integer> forceLoadRefCountByViewFinder = new HashMap<>();

    public static void trackTv(TVBlockEntity tv) {
        if (tv.getLevel() instanceof ServerLevel sl) {
            loadedTvsByDimension.computeIfAbsent(sl.dimension(), k -> new HashSet<>()).add(tv);
        }
    }

    public static void untrackTv(TVBlockEntity tv) {
        if (tv.getLevel() instanceof ServerLevel sl) {
            Set<TVBlockEntity> tvs = loadedTvsByDimension.get(sl.dimension());
            if (tvs != null) tvs.remove(tv);
        }
    }

    public static List<VistaApi.FeedViewer> getTvViewers(ServerLevel level) {
        List<VistaApi.FeedViewer> viewers = new ArrayList<>();
        for (TVBlockEntity tv : loadedTvsByDimension.getOrDefault(level.dimension(), Set.of())) {
            UUID feedId = tv.getViewingFeedId();
            if (feedId != null && !tv.isRemoved()) {
                viewers.add(new VistaApi.FeedViewer(tv.getBlockPos(), feedId));
            }
        }
        return viewers;
    }

    public static void onServerPlayerTick(ServerPlayer player) {
        int zoneRadius = CommonConfigs.SEND_CHUNKS_VIEWED_BY_VIEW_FINDER.get();
        boolean sendsChunks = zoneRadius > 0;
        boolean forceLoadsChunks = CommonConfigs.LOAD_CHUNKS_VIEWED_BY_VIEW_FINDER.get() || PlatHelper.isDev();
        if (!sendsChunks && !forceLoadsChunks) return;

        long staggeredTime = player.serverLevel().getGameTime() + player.getId();
        if (staggeredTime % SEND_INTERVAL == 0) {
            ChunkMap chunkMap = player.serverLevel().getChunkSource().chunkMap;
            sendLoadedZoneChunks(chunkMap, player, player.getChunkTrackingView());
        }
        if (staggeredTime % SCAN_INTERVAL == 0) {
            refreshWatchedViewFinders(player, zoneRadius, sendsChunks, forceLoadsChunks);
        }
    }

    private static void refreshWatchedViewFinders(ServerPlayer player, int zoneRadius,
                                                  boolean sendsChunks, boolean forceLoadsChunks) {
        ServerExtraChunkViewData viewData = VistaMod.EXTRA_VIEW_AREAS.getOrCreate(player);
        Set<GlobalPos> wanted = findViewFindersWatchedBy(player);
        ResourceKey<Level> dimension = player.level().dimension();
        if (forceLoadsChunks) dontFreezeDimensionsLookedAt(player.getServer(), wanted);

        if (viewData.isWatching(wanted, dimension)) return;
        Set<GlobalPos> watched = viewData.getWatchedViewFinders();

        MinecraftServer server = player.getServer();
        if (forceLoadsChunks) {
            for (GlobalPos viewFinder : wanted) {
                if (!watched.contains(viewFinder)) acquireForceLoad(server, viewFinder, zoneRadius);
            }
            for (GlobalPos viewFinder : watched) {
                if (!wanted.contains(viewFinder)) releaseForceLoad(server, viewFinder, zoneRadius);
            }
        }
        viewData.setWatchedViewFinders(wanted, dimension);

        //TODO: send chunks even if outside of current dim.
        viewData.clearZones();
        ImmutableSet.Builder<GlobalPos> otherDimension = ImmutableSet.builder();
        if (sendsChunks) {
            for (GlobalPos viewFinder : wanted) {
                if (viewFinder.dimension().equals(dimension)) {
                    viewData.addZone(new ChunkPos(viewFinder.pos()), zoneRadius);
                } else {
                    otherDimension.add(viewFinder);
                }
            }
        }
        VistaApi.notifyUnsentViewFindersChanged(player, otherDimension.build(), zoneRadius);
        VistaApi.notifyWatchedViewFindersChanged(player, ImmutableSet.copyOf(wanted), zoneRadius);

        NetworkHelper.sendToClientPlayer(player, new ClientBoundSyncExtraChunksPacket(viewData));
        VistaMod.LOGGER.debug("{} now watches {} view finders, {} in its dimension",
                player.getName().getString(), wanted.size(), viewData.getZones().size());
    }

    public static void sendLoadedZoneChunks(ChunkMap chunkMap, ServerPlayer player, ChunkTrackingView view) {
        ServerExtraChunkViewData viewData = VistaMod.EXTRA_VIEW_AREAS.getOrCreate(player);
        if (viewData.getZones().isEmpty()) return;

        for (ChunkPos pos : viewData.getAllChunks()) {
            if (view.isInViewDistance(pos.x, pos.z) || viewData.isZoneChunkQueued(pos)) continue;
            boolean loadedYet = chunkMap.getChunkToSend(pos.toLong()) != null;
            if (!loadedYet) continue;
            chunkMap.markChunkPendingToSend(player, pos);
            viewData.markZoneChunkQueued(pos);
        }
    }

    private static Set<GlobalPos> findViewFindersWatchedBy(ServerPlayer player) {
        Set<GlobalPos> found = new HashSet<>();
        Set<VistaApi.FeedViewer> visited = new HashSet<>();
        List<GlobalPos> foundAtThisDepth = new ArrayList<>();
        //with portals and such tvs can be seen in any dimension
        Iterable<ServerLevel> levels = VistaApi.hasExtraChunkViews() ?
                player.getServer().getAllLevels() : List.of(player.serverLevel());

        for (ServerLevel level : levels) {
            foundAtThisDepth.addAll(collectShownViewFinders(player, level,
                    (x, z) -> canPlayerSeeChunk(player, level.dimension(), x, z), found, visited));
        }

        //chained ones only after all the directly seen ones otherwise they could eat their depth
        for (int depth = 1; depth < MAX_TV_CHAIN_DEPTH; depth++) {
            List<GlobalPos> foundNext = new ArrayList<>();
            for (GlobalPos viewFinder : foundAtThisDepth) {
                ServerLevel finderLevel = player.getServer().getLevel(viewFinder.dimension());
                if (finderLevel == null) continue;

                ChunkPos center = new ChunkPos(viewFinder.pos());
                BiPredicate<Integer, Integer> finder = (x, z) -> center.getChessboardDistance(x, z) <= CHAINED_TV_SCAN_RADIUS;
                foundNext.addAll(collectShownViewFinders(player, finderLevel, finder, found, visited));
            }
            foundAtThisDepth = foundNext;
        }
        return found;
    }

    private static boolean canPlayerSeeChunk(ServerPlayer player, ResourceKey<Level> dimension, int x, int z) {
        if (player.level().dimension() == dimension && player.getChunkTrackingView().isInViewDistance(x, z)) {
            return true;
        }
        return VistaApi.isSeenThroughExtraView(player, dimension, x, z);
    }

    private static List<GlobalPos> collectShownViewFinders(ServerPlayer player, ServerLevel level,
                                                           BiPredicate<Integer, Integer> isChunkInArea,
                                                           Set<GlobalPos> found, Set<VistaApi.FeedViewer> visited) {
        BroadcastManager broadcasts = BroadcastManager.getInstance(level);
        List<GlobalPos> newOnes = new ArrayList<>();

        for (var viewer : VistaApi.getFeedViewers(level)) {
            if (visited.contains(viewer)) continue;
            ChunkPos tvChunk = VistaSableCompat.projectChunkOutOfSubLevel(level, viewer.pos());
            // TV on a Sable sublevel whose projection no-ops (sublevel held/removed): stale, unreachable
            if (tvChunk == null || !isChunkInArea.test(tvChunk.x, tvChunk.z)) continue;
            visited.add(viewer);

            GlobalPos viewFinder = findViewFinderToSend(player, viewer.feedId(), broadcasts, level, isChunkInArea);
            if (viewFinder == null) continue;
            if (found.add(viewFinder)) {
                newOnes.add(viewFinder);
            }
        }
        return newOnes;
    }

    @Nullable
    private static GlobalPos findViewFinderToSend(ServerPlayer player, UUID feedId, BroadcastManager broadcasts,
                                                  ServerLevel tvLevel, BiPredicate<Integer, Integer> isChunkInArea) {
        IBroadcastLocation feedLocation = broadcasts.getFeedLocationById(feedId);
        if (feedLocation == null) return null;
        GlobalPos viewFinder = feedLocation.getChunkSendPosition();
        if (viewFinder == null) return null;

        //project against the ViewFinder's OWN level (it may be cross-dimension).
        ServerLevel viewFinderLevel = tvLevel.getServer().getLevel(viewFinder.dimension());
        if (viewFinderLevel == null) return viewFinder;
        ChunkPos chunk = VistaSableCompat.projectChunkOutOfSubLevel(viewFinderLevel, viewFinder.pos());
        if (chunk == null) return null;

        //sable syncs sublevels by 3d distance. one in view distance can still be too high up
        boolean onSubLevel = feedLocation instanceof LevelBEBroadcastLocation be
                && SableCompat.isOnSubLevel(viewFinderLevel, be.globalPos().pos());

        boolean nearTv = viewFinderLevel == tvLevel && isChunkInArea.test(chunk.x, chunk.z);
        boolean nearPlayer = canPlayerSeeChunk(player, viewFinder.dimension(), chunk.x, chunk.z);
        boolean alreadySeen = nearTv || nearPlayer;
        boolean alreadyBeingSent = !onSubLevel && alreadySeen;
        if (alreadyBeingSent) return null;
        return GlobalPos.of(viewFinder.dimension(), chunk.getWorldPosition());
    }

    //levels without plyears stop ticking entities after 300 ticks tickets dont count for that. Mainly for cross dim viewing
    private static void dontFreezeDimensionsLookedAt(MinecraftServer server, Set<GlobalPos> viewFinders) {
        for (GlobalPos viewFinder : viewFinders) {
            ServerLevel l = server.getLevel(viewFinder.dimension());

            if (l != null) l.resetEmptyTime();
        }
    }

    private static void acquireForceLoad(MinecraftServer server, GlobalPos viewFinder, int zoneRadius) {
        int refs = forceLoadRefCountByViewFinder.merge(viewFinder, 1, Integer::sum);
        if (refs == 1) setZoneTickets(server, viewFinder, zoneRadius, true);
    }

    private static void releaseForceLoad(MinecraftServer server, GlobalPos viewFinder, int zoneRadius) {
        Integer refs = forceLoadRefCountByViewFinder.get(viewFinder);
        if (refs == null) return;
        if (refs > 1) {
            forceLoadRefCountByViewFinder.put(viewFinder, refs - 1);
        } else {
            forceLoadRefCountByViewFinder.remove(viewFinder);
            setZoneTickets(server, viewFinder, zoneRadius, false);
        }
    }

    public static boolean isForceLoaded(GlobalPos viewFinder) {
        BlockPos corner = new ChunkPos(viewFinder.pos()).getWorldPosition();
        return forceLoadRefCountByViewFinder.containsKey(GlobalPos.of(viewFinder.dimension(), corner));
    }

    //a ticket is named and prevents chunk unload
    private static void setZoneTickets(MinecraftServer server, GlobalPos viewFinder, int zoneRadius, boolean add) {
        ServerLevel level = server.getLevel(viewFinder.dimension());
        if (level == null) return;
        ChunkPos center = new ChunkPos(viewFinder.pos());
        var zone = new ExtraChunkViewData.Zone(center, (byte) zoneRadius);
        for (ChunkPos pos : zone.chunks()) {
            ServerChunkCache cs = level.getChunkSource();
            if (add) {
                cs.addRegionTicket(VIEW_FINDER_TICKET, pos, ENTITY_TICKING_TICKET_RADIUS, center);
            } else {
                cs.removeRegionTicket(VIEW_FINDER_TICKET, pos, ENTITY_TICKING_TICKET_RADIUS, center);
            }
        }
    }

    public static void onPlayerLeave(ServerPlayer player) {
        VistaApi.notifyUnsentViewFindersChanged(player, ImmutableSet.of(), 0);
        VistaApi.notifyWatchedViewFindersChanged(player, ImmutableSet.of(), 0);
        int zoneRadius = CommonConfigs.SEND_CHUNKS_VIEWED_BY_VIEW_FINDER.get();
        ServerExtraChunkViewData viewData = VistaMod.EXTRA_VIEW_AREAS.getOrCreate(player);
        for (GlobalPos viewFinder : viewData.getWatchedViewFinders()) {
            releaseForceLoad(player.getServer(), viewFinder, zoneRadius);
        }
        viewData.clearWatched();
    }

    public static void clearAll(MinecraftServer server) {
        int zoneRadius = CommonConfigs.SEND_CHUNKS_VIEWED_BY_VIEW_FINDER.get();
        for (GlobalPos viewFinder : forceLoadRefCountByViewFinder.keySet()) {
            setZoneTickets(server, viewFinder, zoneRadius, false);
        }
        forceLoadRefCountByViewFinder.clear();
        loadedTvsByDimension.clear();
        SoundPacketListener.clearAll();
    }
}
