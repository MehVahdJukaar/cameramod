package net.mehvahdjukaar.vista.common.chunk_tracking;

import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class ServerExtraChunkViewData extends ExtraChunkViewData {

    private final Set<GlobalPos> watchedViewFinders = new HashSet<>();
    private final Set<Long> queuedZoneChunks = new HashSet<>();
    @Nullable
    private ResourceKey<Level> watchedFromDimension;

    public ServerExtraChunkViewData() {
    }

    @Override
    public void clearZones() {
        super.clearZones();
        queuedZoneChunks.clear();
    }

    public Set<GlobalPos> getWatchedViewFinders() {
        return Collections.unmodifiableSet(watchedViewFinders);
    }

    public boolean isWatching(Set<GlobalPos> viewFinders, ResourceKey<Level> fromDimension) {
        return fromDimension == watchedFromDimension && (watchedViewFinders.equals(viewFinders));
    }

    public void setWatchedViewFinders(Set<GlobalPos> viewFinders, ResourceKey<Level> fromDimension) {
        watchedViewFinders.clear();
        watchedViewFinders.addAll(viewFinders);
        watchedFromDimension = fromDimension;
    }

    public void clearWatched() {
        clearZones();

        watchedViewFinders.clear();
        watchedFromDimension = null;
    }

    public boolean isZoneChunkQueued(ChunkPos pos) {
        return queuedZoneChunks.contains(pos.toLong());
    }

    public void markZoneChunkQueued(ChunkPos pos) {
        queuedZoneChunks.add(pos.toLong());
    }
}
