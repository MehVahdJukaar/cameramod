package net.mehvahdjukaar.vista.configs;

import net.mehvahdjukaar.moonlight.api.platform.PlatHelper;
import net.mehvahdjukaar.moonlight.api.platform.configs.ConfigBuilder;
import net.mehvahdjukaar.moonlight.api.platform.configs.ConfigType;
import net.mehvahdjukaar.moonlight.api.platform.configs.ModConfigHolder;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.api.client.ScalingMode;
import net.mehvahdjukaar.vista.client.textures.perspective.LiveFeedTexturesManager;
import net.mehvahdjukaar.vista.client.textures.perspective.MirrorTextureManager;
import net.mehvahdjukaar.vista.integration.CompatHandler;

import java.util.List;
import java.util.Random;
import java.util.function.Supplier;
import java.util.regex.Pattern;

public class ClientConfigs {

    public static void init() {
    }

    public static final ModConfigHolder SPEC;

    public static final Supplier<Integer> RENDER_DISTANCE;
    public static final Supplier<Float> TV_GLOW_STRENGTH;
    public static final Supplier<Integer> MIRROR_RENDER_DISTANCE;
    public static final Supplier<Integer> MIRROR_RESOLUTION_SCALE;
    public static final Supplier<Double> MIRROR_MAX_UPDATE_FPS;
    public static final Supplier<Double> MIRROR_MIN_UPDATE_FPS;
    public static final Supplier<Double> MIRROR_IDLE_UPDATE_FPS;
    public static final Supplier<Double> MIRROR_THROTTLING_UPDATE_MS;
    public static final Supplier<MirrorRecursionMode> MIRROR_RECURSION_MODE;
    public static final Supplier<Integer> MIRROR_MAX_RECURSION_DEPTH;
    public static final Supplier<Double> MIRROR_RECURSION_RES_DIVIDER;
    public static final Supplier<Double> MIRROR_RECURSION_DIST_DIVIDER;
    public static final Supplier<Boolean> MIRROR_SMOOTH;
    public static final Supplier<Double> MAX_UPDATE_FPS;
    public static final Supplier<Double> MIN_UPDATE_FPS;
    public static final Supplier<Double> THROTTLING_UPDATE_MS;
    public static final Supplier<Double> UPDATE_DISTANCE;
    public static final Supplier<Integer> LIVE_FEED_RESOLUTION_SCALE;
    public static final Supplier<Boolean> RENDER_DEBUG;
    public static final Supplier<LinkedFeedDisplayMode> LINKED_FEED_DISPLAY_MODE;
    public static final Supplier<Boolean> SCALE_PIXELS;
    public static final Supplier<Boolean> TURN_OFF_EFFECTS;
    public static final Supplier<Float> PIXEL_DENSITY;
    public static final Supplier<Float> VIGNETTE;
    public static final Supplier<Boolean> SCREEN_EFFECTS;
    public static final Supplier<Boolean> ENABLE_FFMPEG;
    public static final Supplier<Integer> WEB_RESOLUTION_SCALE;
    public static final Supplier<ScalingMode> SCALING_MODE;
    public static final Supplier<ScalingMode> PICTURE_TAPE_SCALING_MODE;
    public static final Supplier<Integer> PROJECTOR_RENDER_DISTANCE;
    public static final Supplier<Double> PROJECTOR_UPDATE_DISTANCE;
    public static final Supplier<Float> PROJECTOR_INTENSITY;
    public static final Supplier<Boolean> PROJECTOR_FANCY_BEAM;
    public static final Supplier<Float> PROJECTOR_BEAM_STRENGTH;
    public static final Supplier<Boolean> BILINEAR;
    public static final Supplier<EngineMode> VIDEO_ENGINE;
    public static final Supplier<AudioMode> AUDIO_MODE;
    public static final Supplier<Double> AUDIO_VOLUME;
    public static final Supplier<List<String>> SAFE_URLS;
    public static final Supplier<Boolean> NO_IRIS_WARN;
    public static final Supplier<Boolean> NO_VEIL_WARN;
    public static final Supplier<Boolean> SKIP_MOD_RENDER_EVENTS;
    public static final Supplier<Boolean> SKIP_PARTICLES;
    public static final Supplier<Boolean> SKIP_TRANSLUCENCY_SORTING;
    public static Pattern safeRegex;


    static {
        ConfigBuilder builder = ConfigBuilder.create(VistaMod.MOD_ID, ConfigType.CLIENT);
        builder.enableSidePanel();

        builder.icon("mirror").push("mirror");
        MIRROR_RENDER_DISTANCE = builder
                .comment("Block entity render distance for mirrors. Mirrors beyond this distance will not render their reflection.")
                .define("render_distance", 64, 1, 2048);
        MIRROR_RESOLUTION_SCALE = builder
                .comment("Scale factor for mirror reflection resolution. Each mirror block is 16 virtual pixels wide; this multiplies that area. Higher values are sharper but more expensive.")
                .define("resolution_scale", 8, 1, 32);
        MIRROR_MAX_UPDATE_FPS = builder
                .comment("How many times per second a mirror re-renders its reflection at most. Throttling and the idle rate below can only lower it. Lowering this will improve performance but make the reflection choppier")
                .define("max_update_fps", 60.0, 1, 240);
        MIRROR_MIN_UPDATE_FPS = builder
                .comment("The minimum update fps for mirrors. The mod will throttle update rate when fps are low so this serves as a lower limit")
                .define("min_update_fps", 10.0, 1, 240);
        MIRROR_IDLE_UPDATE_FPS = builder
                .comment("Caps the update fps while the camera stands still. A flat mirror only changes when the eye moves, so standing still only needs to keep up with moving entities")
                .define("idle_update_fps", 10.0, 1, 240);
        MIRROR_THROTTLING_UPDATE_MS = builder
                .comment("The maximum number of milliseconds all mirror reflections can take per frame before fps throttling begins")
                .define("throttling_update_ms", 6.0, 0, 1000000);
        MIRROR_SMOOTH = builder
                .comment("Smooth the mirror reflection with bilinear texture filtering. Enabled gives a softer, less pixelated reflection; disabled keeps it crisp and pixelated.")
                .define("smooth_reflection", false);

        builder.push("recursion");
        MIRROR_RECURSION_MODE = builder
                .comment("How mirrors inside mirrors are handled. OFF: nested mirrors don't render at all.. SHARED (cheap): each mirror reuses its own reflection texture when seen inside another. Fine at a glance, but the deeper reflections won't slide correctly as you move. RECURSIVE (expensive): every chain gets its own render with correct parallax, up to max_depth. Past the cap the nested mirror isn't drawn. Also applies to tvs seen in mirrors.")
                .define("mode", MirrorRecursionMode.RECURSIVE);
        MIRROR_MAX_RECURSION_DEPTH = builder
                .comment("Max nesting depth in RECURSIVE recursion mode. 0 = no recursion (equivalent to OFF). 1 = one level of correct nested reflection. Each extra level multiplies cost, but resolution_divider and distance_divider attenuate per-level cost.")
                .define("max_depth", 1, 0, 8);
        MIRROR_RECURSION_RES_DIVIDER = builder
                .comment("Per-level resolution divider for RECURSIVE recursion mode. Texture resolution at depth D = base * (1 / divider^D). 2.0 means each nesting halves resolution.")
                .define("resolution_divider", 2.0, 1.0, 16.0);
        MIRROR_RECURSION_DIST_DIVIDER = builder
                .comment("Per-level render-distance divider for RECURSIVE recursion mode. Render distance at depth D = base / divider^D. 2.0 means each nesting halves render distance.")
                .define("distance_divider", 2.0, 1.0, 16.0);
        builder.pop(); // recursion
        builder.pop(); // mirror

        builder.icon("television").push("television");
        RENDER_DISTANCE = builder
                .comment("Render distance that television will use when rendering the live feed. Decreasing this will improve the performance of TVs, possibly by a lot")
                .define("render_distance", 64, 1, 2048);
        TV_GLOW_STRENGTH = builder
                .comment("Brightness of the light glow coming out of the screen. 0 to disable")
                .defineSlider("glow_strength", 0f, 0f, 1f);

        builder.comment("Turns off all the tv screen effects and draws it as a simple texture. Disabling can make the render slightly faster. All below options will be ignored if this is disabled");
        SCREEN_EFFECTS = builder.pushFeature("screen_effects");
        PIXEL_DENSITY = builder
                .comment("Pixel density of televisions, in pixels per block side")
                .define("pixel_density", 1.37f, 0.1f, 10);
        SCALE_PIXELS = builder.comment("Make connected tvs have higher pixel density, such that the per block pixel density is constant")
                .define("constant_pixel_density", true);
        VIGNETTE = builder
                .comment("Amount of vignette effect applied to television live feed (0 = none, 1 = full)")
                .define("vignette", 1f, 0f, 1f);
        TURN_OFF_EFFECTS = builder
                .comment("Plays an animation when the television is turned off or on")
                .define("turn_off_animation", true);
        builder.pop(); // screen_effects

        builder.icon("hollow_cassette").push("live_feed");
        MAX_UPDATE_FPS = builder
                .comment("How many times per second the television updates its live feed texture at most. Throttling can only lower it. Lowering this will improve performance but make the video less smooth, fractions work too")
                .define("max_update_fps", 10.0, 1, 60);
        MIN_UPDATE_FPS = builder
                .comment("The minimum update fps for live feed. The mod will throttle update rate when fps are low so this serves at a lower limit")
                .define("min_update_fps", 4.0, 1, 60); //once every 5 ticks
        THROTTLING_UPDATE_MS = builder
                .comment("The maximum number of milliseconds all the logic for updating live feeds can take before fps throttling begins. Lowering this will improve performance but make the video less smooth. 16.66ms equals to 5fps")
                .define("throttling_update_ms", 16.66, 0, 1000000);

        UPDATE_DISTANCE = builder
                .comment("Distance from a TV after which the feed will update in real time")
                .define("update_distance", 24, 1, 512d);

        LIVE_FEED_RESOLUTION_SCALE = builder
                .worldReload()
                .comment("Scale factor for live feed resolution. A tv screen is 12x12 pixels, this number multiplies that area")
                .define("resolution_scale", 8, 1, 32);

        RENDER_DEBUG = builder
                .comment("Enables rendering of debug information for televisions")
                .define("render_debug", false);

        LINKED_FEED_DISPLAY_MODE = builder
                .comment("What a hollow cassette's tooltip reveals about its linked target once linked. HIDDEN: nothing is shown. COORDINATES: the exact block coordinates are shown. CIPHERED (default): a 5-letter word rendered in the enchanting table's font is shown instead, unique to that link but unreadable, so you can tell cassettes apart without leaking the actual location")
                .define("linked_feed_display_mode", LinkedFeedDisplayMode.CIPHERED);

        CompatHandler.addConfigs(builder);

        builder.pop(); // live_feed
        builder.pop(); // television

        builder.icon("projector").push("projector");
        PROJECTOR_RENDER_DISTANCE = builder
                .comment("Block entity render distance for projectors")
                .define("render_distance", 96, 1, 2048);
        PROJECTOR_UPDATE_DISTANCE = builder
                .comment("Distance from a projector after which the feed will update in real time")
                .define("update_distance", 32, 1, 512d);
        PROJECTOR_INTENSITY = builder
                .comment("Brightness of the projected image")
                .define("intensity", 0.6f, 0f, 4f);
        PROJECTOR_FANCY_BEAM = builder
                .comment("Shader driven beam")
                .define("fancy_beam", new Random().nextBoolean()); //let's AB test
        PROJECTOR_BEAM_STRENGTH = builder
                .comment("Brightness of the beam")
                .define("beam_strength", 0.08f, 0f, 1f);
        builder.pop();

        builder.icon("picture_tape").push("picture_tape");
        PICTURE_TAPE_SCALING_MODE = builder
                .comment("How a picture is fitted onto the TV screen when the two don't have the same shape")
                .define("scaling_mode", ScalingMode.COVER);
        builder.pop(); // picture_tape

        builder.icon("wave_gate").push("wave_gate");
        VIDEO_ENGINE = CompatHandler.WATERMEDIA ? builder.worldReload().comment("Toggle between local FFmpeg driven video loading and WaterMedia mod usage. Requires Watermedia 3 mod. FFmpeg mode has improved visuals and functionality, and likely supports more media types. Watermedia on the other hand supports youtube links. The first mode uses both, prioritizing our local FFmpeg impl and falling back to watermedia on media player links.")
                                                  .define("media_engine", EngineMode.TRY_FFMPEG_FIRST_THEN_VLC) : () -> EngineMode.TRY_FFMPEG_FIRST_THEN_VLC;
        ENABLE_FFMPEG = builder
                .icon("wave_gate")
                .gameRestart()
                .comment("Enable FFmpeg use. This is needed if you want to use the Wave Gate")
                .define("ffmpeg_enabled", true);
        WEB_RESOLUTION_SCALE = builder
                .worldReload()
                .comment("Scale factor for web images resolution")
                .define("resolution_scale", 8, 1, 32);
        SCALING_MODE = builder
                .comment("Scaling mode for web images")
                .define("scaling_mode", ScalingMode.COVER);
        BILINEAR = builder.comment("Enable bilinear sampling for rescaled images. Enable for a less pixelated look")
                .define("bilinear_sampling", false);
        AUDIO_MODE = builder.comment("When wave gates with TVs videos play their audio. Speaker mode means  you need a speaker block or noteblock next to the TV (or other tagged blocks)")
                .define("audio_mode", AudioMode.REQUIRE_SPEAKER);
        AUDIO_VOLUME = builder.comment("Volume scale for videos audio. Applied on top of the Blocks sound slider")
                .define("audio_volume", 1.0, 0.0, 1.0);
        SAFE_URLS = builder.worldReload().comment("A list of regex which will filter out valid URLs. At least one of these must match for a URL video to work")
                .define("safe_urls", List.of());
        builder.pop(); // wave_gate

        builder.push("performance");
        SKIP_MOD_RENDER_EVENTS = builder
                .comment("Don't fire other mods level render events in mirrors and feeds. Can make them faster in big modpacks at the cost of visual accuracy. Turn ON to have more stuff render in mirrors and feeds")
                .define("skip_mod_render_events", true);
        SKIP_PARTICLES = builder
                .comment("Skip particles in mirrors and live feeds")
                .define("skip_particles", true);
        SKIP_TRANSLUCENCY_SORTING = builder
                .comment("Don't sort translucent blocks for tv and mirrors. Faster, but overlapping translucent geometry can look wrong")
                .define("skip_translucency_sorting", true);
        builder.pop();

        if (CompatHandler.IRIS || CompatHandler.VEIL) {
            builder.push("general");
            NO_IRIS_WARN = CompatHandler.IRIS ? builder.comment("Disables the warning screen shown when Iris is installed without Iris Bonk")
                    .define("iris_warn_screen_off", false) : () -> false;
            NO_VEIL_WARN = CompatHandler.VEIL ? builder.comment("Disables the warning screen shown when Veil is installed without Veil Bonk")
                    .define("veil_warn_screen_off", false) : () -> false;
            builder.pop();
        } else {
            NO_IRIS_WARN = () -> false;
            NO_VEIL_WARN = () -> false;
        }

        builder.onChange(() -> {
            List<String> elements = SAFE_URLS.get();
            if (elements.isEmpty()) {
                safeRegex = Pattern.compile(".*");
            } else {
                String combined = String.join("|", elements);
                safeRegex = Pattern.compile(combined);
            }
            LiveFeedTexturesManager.resetScheduler();
            MirrorTextureManager.resetScheduler();
        });
        SPEC = builder.build();
        SPEC.forceLoad();
    }

    public static boolean rendersDebug() {
        return RENDER_DEBUG.get();
    }


    public static boolean canUseFFmpeg() {
        return ENABLE_FFMPEG.get();
    }

    public static boolean canUseWatermedia() {
        if (PlatHelper.isDev()) return true;
        return CompatHandler.WATERMEDIA && VIDEO_ENGINE.get() == EngineMode.USE_VLC;
    }

    public static void turnOffFFmpeg() {
        SPEC.manuallySetValue(ENABLE_FFMPEG, false);
    }

    public static void disableIrisWarn() {
        SPEC.manuallySetValue(NO_IRIS_WARN, true);
    }

    public static void disableVeilWarn() {
        SPEC.manuallySetValue(NO_VEIL_WARN, true);
    }

    public static boolean isSafeUrl(String input) {
        return safeRegex.matcher(input).find();
    }

    public enum EngineMode {
        TRY_FFMPEG_FIRST_THEN_VLC,
        USE_FFMPEG,
        USE_VLC
    }

    public enum AudioMode {
        OFF,
        REQUIRE_SPEAKER,
        ON;

        public boolean isOn(boolean hasSpeaker) {
            return this == ON || (this == REQUIRE_SPEAKER && hasSpeaker);
        }
    }

    public enum MirrorRecursionMode {
        OFF,
        SHARED,
        RECURSIVE
    }

    public enum LinkedFeedDisplayMode {
        HIDDEN,
        COORDINATES,
        CIPHERED
    }
}
