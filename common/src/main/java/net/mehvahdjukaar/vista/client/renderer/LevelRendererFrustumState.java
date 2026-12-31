package net.mehvahdjukaar.vista.client.renderer;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.mehvahdjukaar.moonlight.api.misc.WeakHashSet;
import net.mehvahdjukaar.vista.client.chunk_tracking.IPinnableRenderSection;
import net.mehvahdjukaar.vista.integration.CompatHandler;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public class LevelRendererFrustumState {

    private static final Set<LevelRendererFrustumState> FEED_STATES = new WeakHashSet<>();
    private static final Object STATES_LOCK = new Object();
    private static final AtomicReference<SectionOcclusionGraph> MC_OWN_GRAPH = new AtomicReference<>(null);

    private int lastCameraSectionX = Integer.MIN_VALUE;
    private int lastCameraSectionY = Integer.MIN_VALUE;
    private int lastCameraSectionZ = Integer.MIN_VALUE;
    private double prevCamX = Double.MIN_VALUE;
    private double prevCamY = Double.MIN_VALUE;
    private double prevCamZ = Double.MIN_VALUE;
    private double prevCamRotX = Double.MIN_VALUE;
    private double prevCamRotY = Double.MIN_VALUE;
    @Nullable
    private ViewArea viewArea; //same as the actual one as this doesnt change actualy. unless we want to add it in the fufture to make far away cameras load
    private int lastViewDistance;

    @Nullable
    //lazy initialized
    private volatile SectionOcclusionGraph sectionOcclusionGraph;
    private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;

    public LevelRendererFrustumState() {
        this(true);
    }

    private LevelRendererFrustumState(boolean ownedByFeed) {
        if (ownedByFeed) {
            visibleSections = new ObjectArrayList<>();
            registerFeedState(this);
        }
    }

    public static void invalidateFeedGraphs() {
        synchronized (STATES_LOCK) {
            for (LevelRendererFrustumState state : FEED_STATES) {
                SectionOcclusionGraph graph = state.getOcclusionGraph();
                if (graph != null) graph.invalidate();
            }
        }
    }

    public static void removePinnedFromVisibleSections(LevelRenderer lr) {
        lr.visibleSections.removeIf(s -> ((IPinnableRenderSection) s).vista$isPinned());

        synchronized (STATES_LOCK) {
            for (LevelRendererFrustumState state : FEED_STATES) {
                state.removePinnedSections();
            }
        }
    }

    public static void registerFeedState(LevelRendererFrustumState state) {
        synchronized (STATES_LOCK) {
            FEED_STATES.add(state);
        }
    }

    public static void onLevelRendererAllChanged() {
        synchronized (STATES_LOCK) {
            for (LevelRendererFrustumState state : FEED_STATES) {
                state.resetForLevelRendererReload();
            }
        }
        MC_OWN_GRAPH.set(null);
    }

    public static void setMainGraph(@Nullable SectionOcclusionGraph graph) {
        MC_OWN_GRAPH.set(graph);
    }

    public static void clearFeedStates() {
        MC_OWN_GRAPH.set(null);
        synchronized (STATES_LOCK) {
            FEED_STATES.clear();
        }
    }

    //very ugly because these can be called on another thread

    public static void onChunkLoaded(ChunkPos chunkPos, SectionOcclusionGraph sectionOcclusionGraph) {
        forEachOtherGraph(sectionOcclusionGraph, g -> g.onChunkLoaded(chunkPos));
    }

    public static void onRecentlyCompiledSection(SectionRenderDispatcher.RenderSection renderSection, SectionOcclusionGraph sectionOcclusionGraph) {
        forEachOtherGraph(sectionOcclusionGraph, g -> g.onSectionCompiled(renderSection));
    }

    private static void forEachOtherGraph(SectionOcclusionGraph caller, Consumer<SectionOcclusionGraph> action) {
        if (CompatHandler.SODIUM) return;
        LevelRendererFrustumState[] snapshot;
        synchronized (STATES_LOCK) {
            snapshot = FEED_STATES.toArray(new LevelRendererFrustumState[0]);
        }
        for (LevelRendererFrustumState state : snapshot) {
            SectionOcclusionGraph graph = state.getOcclusionGraph();
            if (graph != null && graph != caller) {
                action.accept(graph);
            }
        }
        SectionOcclusionGraph old = MC_OWN_GRAPH.get();
        if (old != null && old != caller) {
            action.accept(old);
        }
    }

    //Drops what goes stale when allChanged() releases every section buffer and swaps in a nen ViewArea.
    public void resetForLevelRendererReload() {
        this.sectionOcclusionGraph = null;
        this.visibleSections.clear();
        this.lastViewDistance = 0;
        this.lastCameraSectionX = Integer.MIN_VALUE;
        this.lastCameraSectionY = Integer.MIN_VALUE;
        this.lastCameraSectionZ = Integer.MIN_VALUE;
        this.prevCamX = Double.MIN_VALUE;
        this.prevCamY = Double.MIN_VALUE;
        this.prevCamZ = Double.MIN_VALUE;
        this.prevCamRotX = Double.MIN_VALUE;
        this.prevCamRotY = Double.MIN_VALUE;
    }

    public void copyFrom(LevelRenderer lr) {
        // this.viewArea = lr.viewArea;
        this.lastViewDistance = lr.lastViewDistance;
        this.sectionOcclusionGraph = lr.sectionOcclusionGraph;
        this.lastCameraSectionX = lr.lastCameraSectionX;
        this.lastCameraSectionY = lr.lastCameraSectionY;
        this.lastCameraSectionZ = lr.lastCameraSectionZ;
        this.prevCamX = lr.prevCamX;
        this.prevCamY = lr.prevCamY;
        this.prevCamZ = lr.prevCamZ;
        this.prevCamRotX = lr.prevCamRotX;
        this.prevCamRotY = lr.prevCamRotY;
        this.visibleSections = lr.visibleSections;
    }

    public static LevelRendererFrustumState capture(LevelRenderer lr) {
        var instance = new LevelRendererFrustumState(false);
        instance.copyFrom(lr);
        return instance;
    }

    public void apply(LevelRenderer lr) {
        if (this.sectionOcclusionGraph == null) {
            //dont assing until its ready otherwise concurrency issue
            var graph = new FeedSectionOcclusionGraph();
            graph.waitAndReset(lr.viewArea);
            this.sectionOcclusionGraph = graph;
        }

        //  lr.viewArea = this.viewArea;
        lr.sectionOcclusionGraph = this.sectionOcclusionGraph;
        lr.visibleSections = this.visibleSections;
        lr.lastViewDistance = this.lastViewDistance;
        lr.lastCameraSectionX = this.lastCameraSectionX;
        lr.lastCameraSectionY = this.lastCameraSectionY;
        lr.lastCameraSectionZ = this.lastCameraSectionZ;
        lr.prevCamX = this.prevCamX;
        lr.prevCamY = this.prevCamY;
        lr.prevCamZ = this.prevCamZ;
        lr.prevCamRotX = this.prevCamRotX;
        lr.prevCamRotY = this.prevCamRotY;
    }

    //yeet
    public void removePinnedSections() {
        visibleSections.removeIf(s -> ((IPinnableRenderSection) s).vista$isPinned());
    }

    public SectionOcclusionGraph getOcclusionGraph() {
        return sectionOcclusionGraph;
    }
    

}
