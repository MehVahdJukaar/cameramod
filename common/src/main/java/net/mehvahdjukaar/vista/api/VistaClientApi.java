package net.mehvahdjukaar.vista.api;

import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.api.client.IExtraViewRenderer;
import net.mehvahdjukaar.vista.api.client.IVideoSource;
import net.mehvahdjukaar.vista.api.client.ViewFinderLens;
import net.mehvahdjukaar.vista.api.client.VistaPass;
import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * Stable client public api. Use this class to interact with vista internals
 * If you are using this and some API worthy parts are missing please make a PR instead of mixin into vista
 */
public class VistaClientApi {

    private static final List<IExtraViewRenderer> EXTRA_VIEW_RENDERERS = new CopyOnWriteArrayList<>();
    private static final List<ViewFinderLens> LENSES = new CopyOnWriteArrayList<>();
    private static final Map<Class<?>, Function<VideoContent, IVideoSource>> VIDEO_SOURCES = new ConcurrentHashMap<>();

    /**
     * How an item looks as a view finder lens.
     * Call during client init
     * remember to also add to vista:view_finder_lenses tag
     */
    public static void registerLens(ViewFinderLens lens) {
        LENSES.add(lens);
    }

    public static ViewFinderLens getLensFor(ItemStack stack) {
        for (ViewFinderLens lens : LENSES) {
            if (lens.isFor(stack)) {
                return lens;
            }
        }
        return ViewFinderLens.DEFAULT;
    }

    /**
     * How a VideoContent type is played by tvs and projectors.
     * Call during client init
     */
    public static <T extends VideoContent> void registerVideoSource(Class<T> type, Function<T, IVideoSource> factory) {
        var previous = VIDEO_SOURCES.put(type, c -> factory.apply(type.cast(c)));
        if (previous != null) {
            VistaMod.LOGGER.warn("Video source for {} was registered twice", type.getName());
        }
    }

    public static IVideoSource createVideoSource(VideoContent content) {
        var factory = VIDEO_SOURCES.get(content.getClass());
        if (factory == null) return IVideoSource.NO_SIGNAL;
        return factory.apply(content);
    }

    /**
     * Lens of the view being rendered right now. Be it from pass or from player view finder
     */
    public static ViewFinderLens getActiveLens() {
        return VistaLevelRenderer.getActiveLens();
    }

    /**
     * Call during client init
     */
    public static void registerExtraViewRenderer(IExtraViewRenderer renderer) {
        EXTRA_VIEW_RENDERERS.add(renderer);
    }



    /**
     * Are we currently rendering a mirror or camera view?
     */
    public static boolean isRenderingVistaPass() {
        return VistaLevelRenderer.isRenderingVistaPass();
    }

    /**
     * The feed or mirror pass being rendered right now
     */
    @Nullable
    public static VistaPass getCurrentVistaPass() {
        return VistaLevelRenderer.getCurrentPass();
    }

    /**
     * Is view finder being controlled?
     */
    public static boolean isUsingViewFinder() {
        return ViewFinderController.isActive();
    }


    @ApiStatus.Internal
    public static List<IExtraViewRenderer> getExtraViewRenderers() {
        return EXTRA_VIEW_RENDERERS;
    }

    @ApiStatus.Internal
    public static boolean isOtherModRenderingExtraView() {
        for (var r : EXTRA_VIEW_RENDERERS) {
            if (r.isRenderingExtraView()) return true;
        }
        return false;
    }
}
