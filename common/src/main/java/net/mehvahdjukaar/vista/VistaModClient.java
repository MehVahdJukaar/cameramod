package net.mehvahdjukaar.vista;

import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.mehvahdjukaar.moonlight.api.client.CoreShaderContainer;
import net.mehvahdjukaar.moonlight.api.client.gui.ConfigScreenExtensions;
import net.mehvahdjukaar.moonlight.api.misc.EventCalled;
import net.mehvahdjukaar.moonlight.api.platform.ClientHelper;
import net.mehvahdjukaar.moonlight.api.platform.PlatHelper;
import net.mehvahdjukaar.moonlight.api.platform.RegHelper;
import net.mehvahdjukaar.moonlight.api.util.Utils;
import net.mehvahdjukaar.vista.api.VideoContent;
import net.mehvahdjukaar.vista.api.VistaClientApi;
import net.mehvahdjukaar.vista.api.client.IVideoSource;
import net.mehvahdjukaar.vista.client.AdaptiveUpdateScheduler;
import net.mehvahdjukaar.vista.client.SuspendedDustParticle;
import net.mehvahdjukaar.vista.client.ViewFinderController;
import net.mehvahdjukaar.vista.client.VistaDynamicResources;
import net.mehvahdjukaar.vista.client.chunk_tracking.ClientPinnedChunksManager;
import net.mehvahdjukaar.vista.client.renderer.*;
import net.mehvahdjukaar.vista.client.textures.CassetteTexturesManager;
import net.mehvahdjukaar.vista.client.textures.perspective.LiveFeedTexturesManager;
import net.mehvahdjukaar.vista.client.textures.perspective.MirrorTextureManager;
import net.mehvahdjukaar.vista.client.textures.web.WebTexturesManager;
import net.mehvahdjukaar.vista.client.ui.ModWarningScreen;
import net.mehvahdjukaar.vista.client.ui.TvShowcaseWidget;
import net.mehvahdjukaar.vista.client.ui.ViewFinderScreen;
import net.mehvahdjukaar.vista.client.ui.VistaWelcomeScreen;
import net.mehvahdjukaar.vista.client.ui.picture_tape.MapTapeEntryRenderer;
import net.mehvahdjukaar.vista.client.ui.picture_tape.PictureTapeScreen;
import net.mehvahdjukaar.vista.client.video_source.BroadcastVideoSource;
import net.mehvahdjukaar.vista.client.video_source.CassetteTapeVideoSource;
import net.mehvahdjukaar.vista.client.video_source.PictureTapeVideoSource;
import net.mehvahdjukaar.vista.client.video_source.WebUrlVideoSource;
import net.mehvahdjukaar.vista.client.web.audio.TvSpeakerSoundInstance;
import net.mehvahdjukaar.vista.client.web.ffmpeg.FFmpeg;
import net.mehvahdjukaar.vista.client.web.ffmpeg.FFmpegManager;
import net.mehvahdjukaar.vista.common.cassette.BurnedCassetteItem;
import net.mehvahdjukaar.vista.common.chunk_tracking.ExtraChunkViewData;
import net.mehvahdjukaar.vista.common.tv.TVBlockEntity;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.mehvahdjukaar.vista.configs.CommonConfigs;
import net.mehvahdjukaar.vista.integration.CompatHandler;
import net.mehvahdjukaar.vista.integration.joy_of_painting.CanvasTapeTextures;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Function;

import static net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;

public class VistaModClient {

    private static final ResourceLocation SHULKER_SHEET = ResourceLocation.withDefaultNamespace("textures/atlas/shulker_boxes.png");

    public static final CoreShaderContainer POSTERIZE_SHADER = new CoreShaderContainer(GameRenderer::getPositionTexColorShader);
    public static final CoreShaderContainer CAMERA_VIEW_SHADER = new CoreShaderContainer(GameRenderer::getRendertypeEntitySolidShader);
    public static final CoreShaderContainer PROJECTOR_SHADER = new CoreShaderContainer(GameRenderer::getRendertypeEntityTranslucentEmissiveShader);
    public static final CoreShaderContainer MIRROR_MATERIAL_SHADER = new CoreShaderContainer(GameRenderer::getRendertypeEntitySolidShader);
    public static final CoreShaderContainer STATIC_SHADER = new CoreShaderContainer(GameRenderer::getPositionColorShader);
    //for iris
    public static final CoreShaderContainer WAVE_GATE_SHADER = new CoreShaderContainer(GameRenderer::getPositionColorTexLightmapShader);

    public static final ModelLayerLocation VIEWFINDER_MODEL = loc("viewfinder");
    public static final Material WAVE_EFFECT = new Material(LOCATION_BLOCKS, VistaMod.res("block/wave_gate/wave"));

    public static final ResourceLocation MIRROR_UNDERLAY = VistaMod.res("textures/block/mirror/underlay.png");
    public static final ResourceLocation MIRROR_OVERLAY = VistaMod.res("textures/block/mirror/overlay.png");
    public static final ResourceLocation LL_OVERLAY = VistaMod.res("textures/cassette_tape/liveleak.png");
    public static final ResourceLocation PAUSE_OVERLAY = VistaMod.res("textures/cassette_tape/pause.png");
    public static final ResourceLocation PAUSE_PLAY_OVERLAY = VistaMod.res("textures/cassette_tape/pause_play.png");
    public static final ResourceLocation DISCONNECT_OVERLAY = VistaMod.res("textures/cassette_tape/disconnect.png");
    public static final ResourceLocation LOADING_OVERLAY = VistaMod.res("textures/cassette_tape/loading_dots.png");
    public static final ResourceLocation BLACK_LOADING_SCREEN = VistaMod.res("loading_dots_black");
    public static final ResourceLocation RETRYING_SCREEN = VistaMod.res("loading_dots_orange");

    public static final ResourceLocation BARS_SCREEN = VistaMod.res("color_bars");
    public static final ResourceLocation FORBIDDEN_SCREEN = VistaMod.res("forbidden");
    public static final ResourceLocation NOT_FOUND_SCREEN = VistaMod.res("not_found");
    public static final ResourceLocation BAD_LINK_SCREEN = VistaMod.res("bad_link");
    public static final ResourceLocation NO_ENERGY_SCREEN = VistaMod.res("no_power");
    public static final ResourceLocation AUDIO_ONLY_SCREEN = VistaMod.res("audio_only");
    public static final ResourceLocation SMILE_SCREEN = VistaMod.res("smile");
    public static final ResourceLocation NEUTRAL_SCREEN = VistaMod.res("neutral");
    public static final ResourceLocation SAD_SCREEN = VistaMod.res("sad");
    public static final ResourceLocation DOWNLOADING_SCREEN = VistaMod.res("download_bar");

    public static final ResourceLocation REFRESH_ICON = VistaMod.res("icon/refresh");

    public static final Material VIEW_FINDER_MATERIAL = new Material(SHULKER_SHEET,
            VistaMod.res("entity/view_finder/viewfinder"));

    public static final Function<Item, @Nullable ResourceLocation> VIEW_FINDER_LENS_EMISSIVE_TEXTURES = Util.memoize(item -> {
        ResourceLocation id = Utils.getID(item);
        if (id.getPath().equals("spider_head") || id.getPath().equals("dragon_head") || id.getPath().equals("enderman_head")) {
            return VistaMod.res("textures/entity/view_finder/lenses/" + id.getPath() + "_emissive.png");
        }
        return null;
    });

    public static final ExtraChunkViewData CLIENT_EXTRA_CHUNK_VIEW_DATA = new ExtraChunkViewData();

    //hack since the resource key to level mapping isn't guaranteed 1:1. Don't even know if this will be used by any mods because in vanilla it isn't
    private static final Map<ResourceKey<Level>, Level> KNOWN_LEVELS_BY_DIMENSION = new MapMaker()
            .weakValues()
            .makeMap();

    @Nullable
    private static volatile CompletableFuture<FFmpeg> ffmpegFuture;

    @Nullable
    public static FFmpeg awaitFFmpeg() {
        var future = ffmpegFuture;
        if (future == null) return null;
        try {
            return future.join();
        } catch (CompletionException e) {
            return null;
        }
    }

    @Nullable
    public static FFmpeg getFFmpegIfReady() {
        if (isFFmpegDownloading()) {
            return null;
        }
        return awaitFFmpeg();
    }

    public static synchronized boolean isFFmpegDownloading() {
        return ffmpegFuture != null && !ffmpegFuture.isDone();
    }

    public static int getFFmpegDownloadProgress() {
        if (!isFFmpegDownloading()) {
            return -1;
        }
        return FFmpegManager.getDownloadProgress();
    }

    private static void instantiateFFmpeg(@Nullable String url) {
        ffmpegFuture = logFailure(FFmpegManager.getOrDownload(url));
    }

    private static void useFFmpeg(FFmpeg ffmpeg) {
        ffmpegFuture = logFailure(CompletableFuture.supplyAsync(() -> FFmpegManager.verifyValid(ffmpeg)));
    }

    private static CompletableFuture<FFmpeg> logFailure(CompletableFuture<FFmpeg> future) {
        return future.whenComplete((ffmpeg, error) -> {
            if (error != null) {
                VistaMod.LOGGER.error("FFmpeg is unavailable, TVs will not play anything", error);
            }
        });
    }

    private static void tryReadyWithoutDownload() {
        if (FFmpegManager.hasManagedBinaries()) {
            instantiateFFmpeg(null);
            return;
        }
        FFmpeg system = FFmpegManager.detectSystemFFmpeg();
        if (system != null) {
            useFFmpeg(system);
        }
    }

    private static ModelLayerLocation loc(String name) {
        return new ModelLayerLocation(VistaMod.res(name), name);
    }

    public static void init() {
        ClientConfigs.init();
        CompatHandler.initClient();
        //init instantly if it's already available without downloading (local binaries or system PATH)
        if (ClientConfigs.canUseFFmpeg()) tryReadyWithoutDownload();

        ClientHelper.addBlockEntityRenderersRegistration(VistaModClient::registerBlockEntityRenderers);
        ClientHelper.addShaderRegistration(VistaModClient::registerShaders);
        ClientHelper.addModelLayerRegistration(VistaModClient::registerModelLayers);
        ClientHelper.addItemColorsRegistration(VistaModClient::registerItemColors);
        ClientHelper.addItemRenderersRegistration(VistaModClient::registerItemRenderers);
        ClientHelper.addMenuScreensRegistration(VistaModClient::registerMenuScreens);
        ClientHelper.addParticleRegistration(VistaModClient::registerParticles);

        ClientHelper.addClientReloadListener(() -> CassetteTexturesManager.INSTANCE, VistaMod.res("gif_manager"));

        RegHelper.registerDynamicResourceProvider(new VistaDynamicResources());


        ClientHelper.addClientSetup(VistaModClient::onClientSetup);

        registerVideoSources();
    }

    private static void registerVideoSources() {
        VistaClientApi.registerVideoSource(VideoContent.None.class, c -> IVideoSource.EMPTY);
        VistaClientApi.registerVideoSource(VideoContent.Noise.class, c -> IVideoSource.NO_SIGNAL);
        VistaClientApi.registerVideoSource(VideoContent.Live.class, c -> new BroadcastVideoSource(c.feedId()));
        VistaClientApi.registerVideoSource(VideoContent.Cassette.class, c -> new CassetteTapeVideoSource(c.tape()));
        VistaClientApi.registerVideoSource(VideoContent.Pictures.class, c -> new PictureTapeVideoSource(c.content()));
        VistaClientApi.registerVideoSource(VideoContent.Url.class, c -> WebUrlVideoSource.fromUrl(c.url()));
    }

    private static void onClientSetup() {
        ClientHelper.registerRenderType(VistaMod.PROJECTOR.get(), RenderType.cutout());
        ItemProperties.register(VistaMod.WAVE_GATE.get().asItem(),
                VistaMod.res("creative"),
                (stack, world, entity, s) -> CommonConfigs.isWaveGateCraftable() ? 0 : 1
        );
        ItemProperties.register(VistaMod.BURNED_CASSETTE.get(),
                VistaMod.res("burned"),
                (stack, world, entity, s) -> BurnedCassetteItem.getUrl(stack).isEmpty() ? 0 : 1
        );
        ConfigScreenExtensions.registerShowcase(VistaMod.MOD_ID, TvShowcaseWidget.INSTANCE);
    }

    @EventCalled
    public static void onFirstScreen(Screen screen) {
        Screen newScreen = screen;
        if (ClientConfigs.canUseFFmpeg() && ffmpegFuture == null) {
            newScreen = new VistaWelcomeScreen(newScreen,
                    VistaModClient::instantiateFFmpeg,
                    () -> instantiateFFmpeg(null),
                    ClientConfigs::turnOffFFmpeg
            );
        }
        if (!PlatHelper.isDev()) {
            if (CompatHandler.VEIL && !CompatHandler.VEIL_BONK && !PlatHelper.getPlatform().isFabric()
                    && !ClientConfigs.NO_VEIL_WARN.get()) {
                newScreen = ModWarningScreen.createVeil(newScreen);
            }
            if (CompatHandler.IRIS && !CompatHandler.IRIS_BONK && !ClientConfigs.NO_IRIS_WARN.get()) {
                newScreen = ModWarningScreen.createIris(newScreen);
            }
        }
        if (newScreen != screen) Minecraft.getInstance().setScreen(newScreen);
    }


    private static void registerItemRenderers(ClientHelper.ItemRendererEvent event) {
        event.register(VistaMod.TV_ITEM.get(), new TvItemRenderer());
    }

    private static void registerMenuScreens(ClientHelper.MenuScreenEvent event) {
        event.register(VistaMod.VIEWFINDER_MENU.get(), ViewFinderScreen::new);
        event.register(VistaMod.PICTURE_TAPE_MENU.get(), PictureTapeScreen::new);
    }

    private static void registerItemColors(ClientHelper.ItemColorEvent event) {
        event.register((itemStack, i) -> {
            if (i == 1) {
                var tape = itemStack.get(VistaMod.CASSETTE_TAPE_COMPONENT.get());
                if (tape == null) return -1;
                return tape.value().color();
            }
            return -1;
        }, VistaMod.CASSETTE.get());
    }

    private static void registerBlockEntityRenderers(ClientHelper.BlockEntityRendererEvent event) {
        event.register(VistaMod.TV_TILE.get(), TvBlockEntityRenderer::new);
        event.register(VistaMod.VIEWFINDER_TILE.get(), ViewFinderBlockEntityRenderer::new);
        event.register(VistaMod.WAVE_GATE_TILE.get(), WaveGateBlockEntityRenderer::new);
        event.register(VistaMod.MIRROR_TILE.get(), MirrorBlockEntityRenderer::new);
        event.register(VistaMod.PROJECTOR_TILE.get(), ProjectorBlockEntityRenderer::new);
    }

    private static void registerShaders(ClientHelper.ShaderEvent event) {
        event.register(VistaMod.res("static_noise"), DefaultVertexFormat.NEW_ENTITY, STATIC_SHADER::assign);
        event.register(VistaMod.res("camera_view"), DefaultVertexFormat.NEW_ENTITY, CAMERA_VIEW_SHADER::assign);
        event.register(VistaMod.res("projector"), DefaultVertexFormat.NEW_ENTITY, PROJECTOR_SHADER::assign);
        event.register(VistaMod.res("mirror_material"), DefaultVertexFormat.NEW_ENTITY, MIRROR_MATERIAL_SHADER::assign);
        event.register(VistaMod.res("wave_gate"), DefaultVertexFormat.NEW_ENTITY, WAVE_GATE_SHADER::assign);
    }

    private static void registerParticles(ClientHelper.ParticleEvent event) {
        event.register(VistaMod.SUSPENDED_DUST.get(), SuspendedDustParticle.Factory::new);
    }

    private static void registerModelLayers(ClientHelper.ModelLayerEvent event) {
        event.register(VIEWFINDER_MODEL, ViewFinderBlockEntityRenderer::createMesh);
    }

    public static void onClientDisconnect() {
        LiveFeedTexturesManager.clear();
        WebTexturesManager.clear();
        MirrorTextureManager.clear();
        VistaLevelRenderer.clear();
        MapTapeEntryRenderer.clear();
        if (CompatHandler.JOY_OF_PAINTING) CanvasTapeTextures.clear();
        CLIENT_EXTRA_CHUNK_VIEW_DATA.clearZones();
        ClientPinnedChunksManager.clear();
        ViewFinderController.stopControlling();
    }

    public static void onClientTick(Minecraft minecraft) {
        WebTexturesManager.tick();
        if (minecraft.isPaused() || minecraft.level == null) return;

        Player p = minecraft.player;
        if (p == null) return;

        ViewFinderController.onClientTick(minecraft);
    }

    public static void notifyNearbyDancers(TVBlockEntity tv, boolean playing) {
        Minecraft mc = Minecraft.getInstance();
        Level level = tv.getLevel();
        AABB aabb = tv.getScreenBlocksBox().inflate(3);
        for (Player player : level.getEntitiesOfClass(Player.class, aabb)) {
            mc.levelRenderer.notifyNearbyEntities(level, tv.getNearestScreenTile(player.position()), playing);
        }
        for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, aabb)) {
            mob.setRecordPlayingNearby(tv.getNearestScreenTile(mob.position()), playing);
        }
    }

    private static boolean soundsPausedByUs = false;

    public static void onRenderTickEnd(Minecraft minecraft) {
        if (minecraft.level != null) {
            AdaptiveUpdateScheduler.runDueUpdates(LiveFeedTexturesManager.SCHEDULER.get(), MirrorTextureManager.SCHEDULER.get());
        }
        LiveFeedTexturesManager.onRenderTickEnd();
        MirrorTextureManager.onRenderTickEnd();
        syncSoundPause(minecraft);
    }

    //tv clock stops with game but speaker stream would keep going. only touch our own channels
    private static void syncSoundPause(Minecraft minecraft) {
        boolean isGamePaused = minecraft.isPaused() && minecraft.screen != null;
        if (!isGamePaused && !soundsPausedByUs) {
            return;
        }

        soundsPausedByUs = isGamePaused;

        var channels = minecraft.getSoundManager().soundEngine.instanceToChannel;
        for (var entry : channels.entrySet()) {
            if (entry.getKey() instanceof TvSpeakerSoundInstance) {
                entry.getValue().execute(isGamePaused ? Channel::pause : Channel::unpause);
            }
        }

    }


    private static boolean preventShiftTillNextKeyUp = false;

    public static void modifyInputUpdate(Input instance, LocalPlayer player) {
        if (ViewFinderController.isActive()) {
            ViewFinderController.onInputUpdate(instance);
            preventShiftTillNextKeyUp = true;
        } else if (preventShiftTillNextKeyUp) {
            if (!instance.shiftKeyDown) {
                preventShiftTillNextKeyUp = false;
            } else {
                instance.shiftKeyDown = false;
            }
        }
    }

    public static void onLevelUnloaded(ClientLevel cl) {
        KNOWN_LEVELS_BY_DIMENSION.remove(cl.dimension());
        LiveFeedTexturesManager.clear();

        CLIENT_EXTRA_CHUNK_VIEW_DATA.clearZones();
        ClientPinnedChunksManager.clear();
    }

    public static void onLevelLoaded(ClientLevel cl) {
        KNOWN_LEVELS_BY_DIMENSION.put(cl.dimension(), cl);
    }

    public static Level getLocalLevel() {
        return Minecraft.getInstance().level;
    }

    @Nullable
    public static Level getLocalLevelByDimension(ResourceKey<Level> dimension) {
        Level local = getLocalLevel();
        if (local != null && local.dimension() == dimension) {
            return local;
        }
        return KNOWN_LEVELS_BY_DIMENSION.get(dimension);
    }
}
