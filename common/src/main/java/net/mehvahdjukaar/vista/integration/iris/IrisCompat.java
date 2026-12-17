package net.mehvahdjukaar.vista.integration.iris;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.gl.IrisRenderSystem;
import net.irisshaders.iris.gl.blending.BlendModeStorage;
import net.irisshaders.iris.gl.blending.DepthColorStorage;
import net.irisshaders.iris.gl.buffer.ShaderStorageBufferHolder;
import net.irisshaders.iris.gl.sampler.SamplerLimits;
import net.irisshaders.iris.pipeline.PipelineManager;
import net.irisshaders.iris.pipeline.VanillaRenderingPipeline;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.irisshaders.iris.uniforms.CapturedRenderingState;
import net.irisshaders.iris.vertices.ImmediateState;
import net.mehvahdjukaar.moonlight.api.platform.configs.ConfigBuilder;
import net.mehvahdjukaar.vista.VistaMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3d;
import org.lwjgl.opengl.GL43C;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

//all thats here is mostly hacks due to millions of assumptions in iris or just broken code and lack of API
public class IrisCompat {

    // true while Vista is rendering a camera pass (should work)
    private static final WorldRenderingPipeline VISTA_PIPELINE = createFeedPipeline();
    private static final ThreadLocal<Boolean> VISTA_RENDERING = ThreadLocal.withInitial(() -> false);
    private static Supplier<Boolean> irisShaderPacksOff;

    private static int feedFrameCounter = 0;
    private static float feedFrameTimeCounter = 0F;
    private static float feedLastFrameTime = 1F / 60F;
    private static long feedLastFrameNanos = 0L;

    public static boolean isFeedRendering() {
        return VISTA_RENDERING.get();
    }

    public static boolean isIrisRenderingLevel() {
        return ImmediateState.isRenderingLevel;
    }

    public static void setIrisRenderingLevel(boolean renderingLevel) {
        ImmediateState.isRenderingLevel = renderingLevel;
    }

    public static int getFeedFrameCounter() {
        return feedFrameCounter;
    }

    public static float getFeedFrameTimeCounter() {
        return feedFrameTimeCounter;
    }

    public static float getFeedLastFrameTime() {
        return feedLastFrameTime;
    }

    private static void advanceFeedClocks() {
        feedFrameCounter = (feedFrameCounter + 1) % 720720;
        long now = System.nanoTime();
        if (feedLastFrameNanos != 0L) {
            float dt = (float) ((now - feedLastFrameNanos) / 1_000_000_000.0);
            feedLastFrameTime = dt;
            feedFrameTimeCounter += dt;
            if (feedFrameTimeCounter >= 3600F) {
                feedFrameTimeCounter = 0F;
            }
        }
        feedLastFrameNanos = now;
    }

    private static WeakReference<RenderTarget> lastFeedCanvas = new WeakReference<>(null);
    @Nullable
    private static ShaderStorageBufferHolder mainSsboHolder = null;
    private static boolean feedRanIrisPipeline = false;

    public static void onFeedCanvasBound(RenderTarget canvas) {
        if (lastFeedCanvas.get() == canvas) return;
        lastFeedCanvas = new WeakReference<>(canvas);
        bumpIrisVersionCounters(canvas);
    }

    private static void bumpIrisVersionCounters(RenderTarget canvas) {
        if (DEPTH_BUFFER_VERSION_FIELD == null && COLOR_BUFFER_VERSION_FIELD == null) return;
        try {
            if (DEPTH_BUFFER_VERSION_FIELD != null) {
                DEPTH_BUFFER_VERSION_FIELD.setInt(canvas, DEPTH_BUFFER_VERSION_FIELD.getInt(canvas) + 1);
            }
            if (COLOR_BUFFER_VERSION_FIELD != null) {
                COLOR_BUFFER_VERSION_FIELD.setInt(canvas, COLOR_BUFFER_VERSION_FIELD.getInt(canvas) + 1);
            }
        } catch (IllegalAccessException e) {
            VistaMod.LOGGER.warn("Failed to bump Iris render-target version counters", e);
        }
    }

    @Nullable
    private static Field lookupIrisRtField(String name) {
        try {
            Field f = RenderTarget.class.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException e) {
            return null;
        }
    }

    @Nullable
    private static final Field DEPTH_BUFFER_VERSION_FIELD = lookupIrisRtField("iris$depthBufferVersion");
    @Nullable
    private static final Field COLOR_BUFFER_VERSION_FIELD = lookupIrisRtField("iris$colorBufferVersion");

    private static WorldRenderingPipeline createFeedPipeline() {
        WorldRenderingSettings settings = WorldRenderingSettings.INSTANCE;
        Map<Field, Object> snapshot = new LinkedHashMap<>();
        try {
            for (Field field : WorldRenderingSettings.class.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                field.setAccessible(true);
                snapshot.put(field, field.get(settings));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            VistaMod.LOGGER.warn("Failed to snapshot Iris world rendering settings", e);
            snapshot.clear();
        }

        WorldRenderingPipeline pipeline = new VanillaRenderingPipeline();

        try {
            for (Map.Entry<Field, Object> entry : snapshot.entrySet()) {
                entry.getKey().set(settings, entry.getValue());
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            VistaMod.LOGGER.warn("Failed to restore Iris world rendering settings", e);
        }
        return pipeline;
    }

    @Nullable
    public static WorldRenderingPipeline getModifiedPipeline() {
        return VISTA_RENDERING.get() && irisShaderPacksOff.get() ? VISTA_PIPELINE : null;
    }

    public static boolean feedHasShaderPack() {
        return !irisShaderPacksOff.get() && Iris.getCurrentPack().isPresent();
    }

    public static boolean shouldSwapDimensionForFeed() {
        return VISTA_RENDERING.get() && !irisShaderPacksOff.get();
    }

    public static Runnable decorateRendererWithoutShaderPacks(Runnable renderTask) {
        return () -> {
            LevelRenderer lr = Minecraft.getInstance().levelRenderer;
            PipelineManager pm = Iris.getPipelineManager();
            boolean oldShadowActive = ShadowRenderer.ACTIVE;
            boolean oldVistaRendering = VISTA_RENDERING.get();
            OldRenderState oldState = OldRenderState.loadFrom(CapturedRenderingState.INSTANCE);

            WorldRenderingPipeline oldLrPipeline = getCurrentPipeline(lr);
            WorldRenderingPipeline oldPmPipeline = getPipelineManagerPipeline(pm);

            try {
                ShadowRenderer.ACTIVE = false;
                VISTA_RENDERING.set(true);
                releaseIrisStateLocks();
                if (!oldVistaRendering) advanceFeedClocks();
                renderTask.run();
            } finally {
                ShadowRenderer.ACTIVE = oldShadowActive;
                VISTA_RENDERING.set(oldVistaRendering);
                oldState.saveTo(CapturedRenderingState.INSTANCE);
                setCurrentPipeline(lr, oldLrPipeline);
                setPipelineManagerPipeline(pm, oldPmPipeline);
                if (!oldVistaRendering) restoreMainSsbos();
            }
        };
    }

    //iris binds ssbos when a pipeline begins, feed pipeline leaves its bound
    public static void onBeforeBeginLevelRendering(@Nullable ShaderStorageBufferHolder holder) {
        if (VISTA_RENDERING.get()) {
            feedRanIrisPipeline = true;
        } else {
            mainSsboHolder = holder;
        }
        if (holder != null) {
            holder.setupBuffers();
        } else {
            unbindSsbos();
        }
    }

    public static void restoreMainSsbos() {
        if (mainSsboHolder != null) {
            mainSsboHolder.setupBuffers();
        } else if (feedRanIrisPipeline) {
            unbindSsbos();
        }
        feedRanIrisPipeline = false;
    }

    public static void onPipelineDestroyed() {
        mainSsboHolder = null;
    }

    private static void unbindSsbos() {
        try {
            int units = Math.min(16, SamplerLimits.get().getMaxShaderStorageUnits());
            for (int i = 0; i < units; i++) {
                IrisRenderSystem.bindBufferBase(GL43C.GL_SHADER_STORAGE_BUFFER, i, 0);
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean isRenderingShadowPass() {
        return ShadowRenderer.ACTIVE;
    }

    private static void releaseIrisStateLocks() {
        BlendModeStorage.restoreBlend();
        DepthColorStorage.unlockDepthColor();
    }

    private static void setCurrentPipeline(LevelRenderer lr, WorldRenderingPipeline oldPipeline) {
        try {
            VANILLA_PIPELINE_FIELD.set(lr, oldPipeline);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    private static WorldRenderingPipeline getCurrentPipeline(LevelRenderer lr) {
        try {
            return (WorldRenderingPipeline) VANILLA_PIPELINE_FIELD.get(lr);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    private static final Field VANILLA_PIPELINE_FIELD = Arrays.stream(LevelRenderer.class.getDeclaredFields())
            .filter(f -> f.getType().equals(WorldRenderingPipeline.class))
            .findFirst()
            .map(p -> {
                p.setAccessible(true);
                return p;
            })
            .orElseThrow(() -> new RuntimeException("Failed to find vanilla pipeline field!"));

    private static final Field PIPELINE_MANAGER_PIPELINE_FIELD = Arrays.stream(PipelineManager.class.getDeclaredFields())
            .filter(f -> f.getType().equals(WorldRenderingPipeline.class))
            .findFirst()
            .map(p -> {
                p.setAccessible(true);
                return p;
            })
            .orElseThrow(() -> new RuntimeException("Failed to find PipelineManager.pipeline field!"));

    private static WorldRenderingPipeline getPipelineManagerPipeline(PipelineManager pm) {
        try {
            return (WorldRenderingPipeline) PIPELINE_MANAGER_PIPELINE_FIELD.get(pm);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    private static void setPipelineManagerPipeline(PipelineManager pm, WorldRenderingPipeline pipeline) {
        try {
            PIPELINE_MANAGER_PIPELINE_FIELD.set(pm, pipeline);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    public static boolean shouldSkipShadows() {
        return VISTA_RENDERING.get();
    }

    public static boolean shouldSkipBobbing() {
        return VISTA_RENDERING.get();
    }

    public static boolean shouldShushDHCompat() {
        return VISTA_RENDERING.get();
    }

    private record OldRenderState(
            Matrix4fc gbufferModelView,
            Matrix4fc gbufferProjection,
            Vector3d fogColor,
            float fogDensity,
            float darknessLightFactor,
            float tickDelta,
            float realTickDelta,
            int currentRenderedBlockEntity,
            int currentRenderedEntity,
            int currentRenderedItem,
            float currentAlphaTest,
            float cloudTime) {

        public void saveTo(CapturedRenderingState state) {
            state.setGbufferModelView(gbufferModelView);
            state.setGbufferProjection((Matrix4f) gbufferProjection);
            state.setFogColor((float) fogColor.x, (float) fogColor.y, (float) fogColor.z);
            state.setFogDensity(fogDensity);
            state.setDarknessLightFactor(darknessLightFactor);
            state.setTickDelta(tickDelta);
            state.setRealTickDelta(realTickDelta);
            state.setCurrentBlockEntity(currentRenderedBlockEntity);
            state.setCurrentEntity(currentRenderedEntity);
            state.setCurrentRenderedItem(currentRenderedItem);
            state.setCurrentAlphaTest(currentAlphaTest);
            state.setCloudTime(cloudTime);
        }

        public static OldRenderState loadFrom(CapturedRenderingState state) {
            return new OldRenderState(
                    new Matrix4f(state.getGbufferModelView()),
                    new Matrix4f(state.getGbufferProjection()),
                    new Vector3d(state.getFogColor()),
                    state.getFogDensity(), state.getDarknessLightFactor(), state.getTickDelta(),
                    state.getRealTickDelta(), state.getCurrentRenderedBlockEntity(), state.getCurrentRenderedEntity(),
                    state.getCurrentRenderedItem(), state.getCurrentAlphaTest(), state.getCloudTime());
        }
    }

    public static void addConfigs(ConfigBuilder builder) {
        irisShaderPacksOff = builder
                .comment("Attempts to disable iris shaders in the live feed view")
                .define("iris_off_hack", true);
    }
}
