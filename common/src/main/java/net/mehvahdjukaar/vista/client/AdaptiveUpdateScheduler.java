package net.mehvahdjukaar.vista.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Spreads a set of expensive per-object updates over frames, keeping their total cost near a ms
 * budget. Driven off render frames rather than ticks, and every object advances by the same rate each
 * frame so they all converge to the same frequency.
 */
//complex math nonsense below
public class AdaptiveUpdateScheduler<ID> {

    private final class Entry {
        //0..1, the update fires when this wraps past 1
        //actually stay above 1 while it waits in the queue
        double phase;
        double lastRequestedMs;
        @Nullable
        Runnable dueUpdate;
        boolean queued;

        private Entry(ID id, double nowMs) {
            this.phase = stablePhaseFromId(id);
            lastRequestedMs = nowMs;
        }

        private void run() {
            Runnable update = dueUpdate;
            dueUpdate = null;
            queued = false;
            phase -= Math.floor(phase);
            long startNanos = System.nanoTime();
            try {
                update.run();
            } finally {
                updateNanosThisFrame += (System.nanoTime() - startNanos);
            }
        }

        private void requeue() {
            due.add(this);
        }
    }

    //stastic so mirrors and tvs are handled together. ugly.
    private static final List<AdaptiveUpdateScheduler<?>.Entry> DUE_THIS_FRAME = new ArrayList<>();
    private static final double FRAME_BUDGET_OVER_AVERAGE = 1.5;
    private static final double MIN_FRAME_BUDGET_MS = 2;

    private final Map<ID, Entry> entries = new HashMap<>();
    private final List<Entry> due = new ArrayList<>();

    private final double maxUpdatesPerSecond;
    private final double minUpdatesPerSecond;

    //throttle when mirrors go slow
    private final double budgetMsPerFrame;
    private final double averageUpdateMsSmoothingMs;

    private final double budgetThrottleSmoothingMs;
    private final double budgetThrottleMaxChangePerFrame;

    //when enabled and game drops below 60fps we slow down still
    private final boolean fpsGuardEnabled;
    private final double fpsGuardFrameMs;
    private final double fpsGuardSmoothingMs;
    //the guard scales our scale. this is a minimum bound ,i.e 20%
    private final double fpsGuardMinScale;


    private final double evictUnseenAfterMs;

    //live state here

    private double averageUpdateMsPerFrame = 0.0;
    private double fpsGuardAverageFrameMs;
    private long updateNanosThisFrame = 0L;
    //1 = within budget, lower = over budget so slow down
    private double budgetThrottle = 1.0;

    private double elapsedMs = 0;
    private double lastFrameMs = 16.667;
    private long lastFrameEndNanos = -1L;
    private long frameCount = 0L;
    private double updatesPerSecondThisFrame;

    private AdaptiveUpdateScheduler(Builder builder
    ) {
        this.maxUpdatesPerSecond = builder.maxUpdatesPerSecond;

        this.minUpdatesPerSecond = builder.minUpdatesPerSecond;
        this.budgetMsPerFrame = builder.budgetMsPerFrame;
        this.averageUpdateMsSmoothingMs = builder.averageUpdateMsSmoothingMs;
        this.budgetThrottleSmoothingMs = builder.budgetThrottleSmoothingMs;
        this.budgetThrottleMaxChangePerFrame = builder.budgetThrottleMaxChangePerFrame;
        this.fpsGuardEnabled = builder.fpsGuardEnabled;
        this.fpsGuardFrameMs = fpsGuardEnabled ? builder.fpsGuardFrameMs : 16.667;
        this.fpsGuardSmoothingMs = builder.fpsGuardSmoothingMs;
        this.fpsGuardMinScale = builder.fpsGuardMinScale;
        this.evictUnseenAfterMs = builder.evictUnseenAfterMs;

        this.fpsGuardAverageFrameMs = this.fpsGuardFrameMs;
        this.updatesPerSecondThisFrame = maxUpdatesPerSecond;
    }

    public double getAverageUpdateMsPerFrame() {
        return this.averageUpdateMsPerFrame;
    }


    public void requestUpdate(ID id, Runnable update) {
        requestUpdate(id, Double.MAX_VALUE, update);
    }

    //maxUpdatesPerSecondForThis caps just this entry below the shared rate. it cant go above it
    public void requestUpdate(ID id, double maxUpdatesPerSecondForThis, Runnable update) {
        //not using computeIfAbsent since its a hot path
        Entry e = entries.get(id);
        if (e == null) {
            e = new Entry(id, elapsedMs - lastFrameMs);
            entries.put(id, e);
        }
        //mirrors come once per frame and tvs or once per tick. step by whatever time passed for them
        double sinceLastRequestMs = elapsedMs - e.lastRequestedMs;
        e.lastRequestedMs = elapsedMs;

        double updatesPerSecond = Math.min(updatesPerSecondThisFrame, maxUpdatesPerSecondForThis);
        e.phase += Mth.clamp(updatesPerSecond * sinceLastRequestMs / 1000.0, 0.0, 1.0);
        if (e.phase >= 1.0) {
            //latest one wins since it has the newest eye
            e.dueUpdate = update;
            if (!e.queued) {
                e.queued = true;
                due.add(e);
            }
        }
    }

    public static void runDueUpdates(AdaptiveUpdateScheduler<?>... schedulers) {
        double averageMs = 0;
        for (var s : schedulers) {
            DUE_THIS_FRAME.addAll(s.due);
            s.due.clear();
            averageMs += s.averageUpdateMsPerFrame;
        }
        if (DUE_THIS_FRAME.isEmpty()) return;
        DUE_THIS_FRAME.sort(Comparator.comparingDouble(e -> -e.phase));

        long frameCapNanos = (long) (Math.max(MIN_FRAME_BUDGET_MS, averageMs * FRAME_BUDGET_OVER_AVERAGE) * 1000000);
        long start = System.nanoTime();
        int i = 0;
        //must always be at least one so nothing can starve
        do {
            DUE_THIS_FRAME.get(i++).run();
        } while (i < DUE_THIS_FRAME.size() && System.nanoTime() - start < frameCapNanos);

        for (; i < DUE_THIS_FRAME.size(); i++) {
            DUE_THIS_FRAME.get(i).requeue();
        }
        DUE_THIS_FRAME.clear();
    }

    public void onEndOfFrame() {
        //not using mc.getFrameTimeNs, that one only times the render part and skips vsync wait and tick
        long now = System.nanoTime();
        if (lastFrameEndNanos > 0) lastFrameMs = Mth.clamp((now - lastFrameEndNanos) / 1_000_000.0, 0.001, 1000);
        lastFrameEndNanos = now;
        elapsedMs += lastFrameMs;

        double updateMsThisFrame = updateNanosThisFrame / 1_000_000.0;
        double averageUpdateAlpha = 1.0 - Math.exp(-lastFrameMs / averageUpdateMsSmoothingMs);

        averageUpdateMsPerFrame = (1.0 - averageUpdateAlpha) * averageUpdateMsPerFrame + averageUpdateAlpha * updateMsThisFrame;
        updateNanosThisFrame = 0L;

        double budgetMs = budgetMsPerFrame * Mth.square(fpsGuardScale());
        double wantedBudgetThrottle = (averageUpdateMsPerFrame <= 0.0)
                ? 1.0
                : Mth.clamp(Math.max(budgetThrottle, 0.01) * budgetMs / averageUpdateMsPerFrame, 0.01, 1.0);

        double budgetThrottleAlpha = 1.0 - Math.exp(-lastFrameMs / budgetThrottleSmoothingMs);
        double smoothedBudgetThrottle = (1.0 - budgetThrottleAlpha) * budgetThrottle + budgetThrottleAlpha * wantedBudgetThrottle;

        //rate limit to avoid jitteryness
        double budgetThrottleChange = Mth.clamp(smoothedBudgetThrottle - budgetThrottle, -budgetThrottleMaxChangePerFrame, +budgetThrottleMaxChangePerFrame);
        budgetThrottle += budgetThrottleChange;

        if (fpsGuardEnabled) {
            double fpsGuardAlpha = 1.0 - Math.exp(-lastFrameMs / fpsGuardSmoothingMs);
            fpsGuardAverageFrameMs = (1.0 - fpsGuardAlpha) * fpsGuardAverageFrameMs + fpsGuardAlpha * lastFrameMs;
        }

        frameCount++;
        updatesPerSecondThisFrame = throttledUpdatesPerSecond();

        if ((frameCount & 0xFF) == 0) {
            double cutoff = elapsedMs - evictUnseenAfterMs;
            entries.entrySet().removeIf(en -> en.getValue().lastRequestedMs < cutoff);
        }
    }

    private double fpsGuardScale() {
        if (!fpsGuardEnabled) return 1;
        //somebody that caps game at 30 isn't lagging
        double frameMs = Math.max(fpsGuardFrameMs, 1000.0 / Minecraft.getInstance().getWindow().getFramerateLimit());
        return Mth.clamp(frameMs / fpsGuardAverageFrameMs, fpsGuardMinScale, 1.0);
    }

    private double throttledUpdatesPerSecond() {
        double updatesPerSecond = Math.max(minUpdatesPerSecond, maxUpdatesPerSecond * budgetThrottle);

        double scale = fpsGuardScale();
        if (scale < 1) {
            //without this 60 second at 30 fps would still be every frame
            double currentFps = 1000.0 / fpsGuardAverageFrameMs;
            updatesPerSecond = Math.max(minUpdatesPerSecond, Math.min(updatesPerSecond, currentFps) * scale);
        }

        return updatesPerSecond;
    }

    public void forceUpdateNextFrame(ID id) {
        Entry e = entries.get(id);
        if (e == null) {
            e = new Entry(id, elapsedMs);
            entries.put(id, e);
        }
        e.lastRequestedMs = elapsedMs;
        double offsetInCycle = e.phase % 1.0;
        e.phase = 2.0 + offsetInCycle;
    }

    private static double stablePhaseFromId(Object id) {
        return (Mth.murmurHash3Mixer(id.hashCode()) >>> 1) / (double) (1L << 31);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private double maxUpdatesPerSecond;
        private double minUpdatesPerSecond;

        private double budgetMsPerFrame = 5.0;
        private double averageUpdateMsSmoothingMs = 300;
        private double budgetThrottleSmoothingMs = 350;
        private double budgetThrottleMaxChangePerFrame = 0.08;

        private boolean fpsGuardEnabled = false;
        private double fpsGuardFrameMs = 16.667;
        private double fpsGuardSmoothingMs = 75;
        private double fpsGuardMinScale = 0.2;

        private double evictUnseenAfterMs = 5000;

        public Builder maxUpdatesPerSecond(double updatesPerSecond) {
            this.maxUpdatesPerSecond = updatesPerSecond;
            return this;
        }

        //never throttled below this
        public Builder minUpdatesPerSecond(double updatesPerSecond) {
            this.minUpdatesPerSecond = updatesPerSecond;
            return this;
        }

        //all updates together may take this long per frame before throttling kicks in
        public Builder budgetMsPerFrame(double ms) {
            this.budgetMsPerFrame = ms;
            return this;
        }

        //share of one frame, 0..1
        public Builder budgetAsShareOfFrame(double fps, double share) {
            return budgetMsPerFrame((1000.0 / fps) * share);
        }

        public Builder averageUpdateMsSmoothingMs(double ms) {
            this.averageUpdateMsSmoothingMs = ms;
            return this;
        }

        public Builder budgetThrottleSmoothingMs(double ms) {
            this.budgetThrottleSmoothingMs = ms;
            return this;
        }

        public Builder budgetThrottleMaxChangePerFrame(double change) {
            this.budgetThrottleMaxChangePerFrame = change;
            return this;
        }

        //under this fps the update rate also gets scaled down by how far below we are
        public Builder slowDownBelowFps(double fps) {
            this.fpsGuardFrameMs = 1000.0 / fps;
            this.fpsGuardEnabled = true;
            return this;
        }


        public Builder fpsGuardSmoothingMs(double ms) {
            this.fpsGuardSmoothingMs = ms;
            return this;
        }

        public Builder fpsGuardMinScale(double scale) {
            this.fpsGuardMinScale = scale;
            return this;
        }

        public Builder evictUnseenAfterSeconds(double seconds) {
            this.evictUnseenAfterMs = seconds * 1000;
            return this;
        }

        public <T> AdaptiveUpdateScheduler<T> build() {
            return new AdaptiveUpdateScheduler<>(this);
        }
    }

}
