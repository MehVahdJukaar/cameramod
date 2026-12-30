package net.mehvahdjukaar.vista;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.mehvahdjukaar.moonlight.api.misc.*;
import net.mehvahdjukaar.moonlight.api.platform.PlatHelper;
import net.mehvahdjukaar.moonlight.api.platform.RegHelper;
import net.mehvahdjukaar.moonlight.api.platform.network.NetworkHelper;
import net.mehvahdjukaar.vista.api.VideoContent;
import net.mehvahdjukaar.vista.api.VistaApi;
import net.mehvahdjukaar.vista.common.ModLootOverrides;
import net.mehvahdjukaar.vista.common.broadcast.BroadcastLocationType;
import net.mehvahdjukaar.vista.common.broadcast.BroadcastManager;
import net.mehvahdjukaar.vista.common.broadcast.LevelBEBroadcastLocation;
import net.mehvahdjukaar.vista.common.cassette.*;
import net.mehvahdjukaar.vista.common.chunk_tracking.ExtraChunkViewData;
import net.mehvahdjukaar.vista.common.chunk_tracking.ServerCameraChunkManager;
import net.mehvahdjukaar.vista.common.chunk_tracking.ServerExtraChunkViewData;
import net.mehvahdjukaar.vista.common.mirror.MirrorBlock;
import net.mehvahdjukaar.vista.common.mirror.MirrorBlockEntity;
import net.mehvahdjukaar.vista.common.mob_gaze.AngeredFromTvCondition;
import net.mehvahdjukaar.vista.common.mob_gaze.EndermanFreezeWhenLookedAtThroughTVGoal;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeContent;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeItem;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeMenu;
import net.mehvahdjukaar.vista.common.projector.ProjectorBlock;
import net.mehvahdjukaar.vista.common.projector.ProjectorBlockEntity;
import net.mehvahdjukaar.vista.common.tv.TVBlock;
import net.mehvahdjukaar.vista.common.tv.TVBlockEntity;
import net.mehvahdjukaar.vista.common.tv.TVItem;
import net.mehvahdjukaar.vista.common.view_finder.ViewFinderBlock;
import net.mehvahdjukaar.vista.common.view_finder.ViewFinderBlockEntity;
import net.mehvahdjukaar.vista.common.view_finder.ViewFinderMenu;
import net.mehvahdjukaar.vista.common.wave_gate.WaveGateBlock;
import net.mehvahdjukaar.vista.common.wave_gate.WaveGateBlockEntity;
import net.mehvahdjukaar.vista.configs.CommonConfigs;
import net.mehvahdjukaar.vista.integration.CompatHandler;
import net.mehvahdjukaar.vista.integration.supplementaries.SuppCompat;
import net.mehvahdjukaar.vista.network.ClientBoundSyncExtraChunksPacket;
import net.mehvahdjukaar.vista.network.ModNetwork;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.RegistryFixedCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Supplier;


public class VistaMod {
    public static final String MOD_ID = "vista";
    public static final Logger LOGGER = LogManager.getLogger("Vista");

    public static ResourceLocation res(String name) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, name);
    }


    //not synced. no need to sync to have all players synced. we just send to each players their own, not the others. hence we handle syncing manually
    //just serves as a way to store stuff on server since server needs to send chunks to players
    public static final IAttachmentType<ServerExtraChunkViewData, ServerPlayer> EXTRA_VIEW_AREAS =
            RegHelper.registerDataAttachment(res("camera_chunks"),
                    () -> RegHelper.AttachmentBuilder.create(ServerExtraChunkViewData::new),
                    ServerPlayer.class);

    public static final ResourceKey<Registry<CassetteTape>> CASSETTE_TAPE_REGISTRY_KEY =
            RegHelper.registerDataPackRegistry(res("cassette_tape"),
                    CassetteTape.DIRECT_CODEC, CassetteTape.DIRECT_CODEC);

    public static final Registry<BroadcastLocationType> BROADCAST_LOCATION_REGISTRY =
            RegHelper.registerRegistry(res("broadcast_location"), true);

    public static final Supplier<BroadcastLocationType> LEVEL_BE_BROADCAST =
            RegHelper.register(res("level_be_location"),
                    () -> LevelBEBroadcastLocation.TYPE, BROADCAST_LOCATION_REGISTRY.key());

    public static final Registry<MapCodec<? extends VideoContent>> VIDEO_CONTENT_REGISTRY =
            RegHelper.registerRegistry(VideoContent.REGISTRY_KEY, true);

    public static final Supplier<MapCodec<? extends VideoContent>> NONE_CONTENT =
            RegHelper.register(res("none"),
                    () -> VideoContent.None.CODEC, VIDEO_CONTENT_REGISTRY.key());

    public static final Supplier<MapCodec<? extends VideoContent>> NOISE_CONTENT =
            RegHelper.register(res("noise"),
                    () -> VideoContent.Noise.CODEC, VIDEO_CONTENT_REGISTRY.key());

    public static final Supplier<MapCodec<? extends VideoContent>> LIVE_CONTENT =
            RegHelper.register(res("live"),
                    () -> VideoContent.Live.CODEC, VIDEO_CONTENT_REGISTRY.key());

    public static final Supplier<MapCodec<? extends VideoContent>> CASSETTE_CONTENT =
            RegHelper.register(res("cassette"),
                    () -> VideoContent.Cassette.CODEC, VIDEO_CONTENT_REGISTRY.key());

    public static final Supplier<MapCodec<? extends VideoContent>> URL_CONTENT =
            RegHelper.register(res("url"),
                    () -> VideoContent.Url.CODEC, VIDEO_CONTENT_REGISTRY.key());

    public static final Supplier<MapCodec<? extends VideoContent>> PICTURES_CONTENT =
            RegHelper.register(res("pictures"),
                    () -> VideoContent.Pictures.CODEC, VIDEO_CONTENT_REGISTRY.key());


    public static final WorldSavedDataType<BroadcastManager> VIEWFINDER_CONNECTION =
            RegHelper.registerWorldSavedData(res("viewfinder_connection"), BroadcastManager::create,
                    () -> BroadcastManager.CODEC, () -> BroadcastManager.STREAM_CODEC, false);

    public static final ResourceLocation CINEMA_ADVANCEMENT = res("husbandry/absolute_cinema");

    @Nullable
    public static final RegSupplier<CreativeModeTab> MOD_TAB = !CompatHandler.VISTA_AERO ? null :
            RegHelper.registerCreativeModeTab(res("vista"), c -> c.title(Component.translatable("tab.vista.vista"))
                    .icon(() -> VistaMod.TV.get().asItem().getDefaultInstance()));

    public static final RegSupplier<Block> TV = RegHelper.registerBlock(res("television"),
            () -> new TVBlock(Block.Properties.of()
                    .sound(SoundType.WOOD)
                    .isRedstoneConductor((blockState, blockGetter, blockPos) -> false)
                    .mapColor(MapColor.COLOR_BROWN)
                    .strength(1.5f)));

    public static final RegSupplier<BlockItem> TV_ITEM = RegHelper.registerItem(res("television"),
            () -> new TVItem(TV.get(), new Item.Properties()));

    public final static RegSupplier<BlockEntityType<TVBlockEntity>> TV_TILE = RegHelper.registerBlockEntityType(
            res("television"), TVBlockEntity::new, TV);

    //not a RegSupplier for vista head addon
    public static final Supplier<Block> VIEWFINDER = RegHelper.registerBlockWithItem(res("viewfinder"),
            () -> new ViewFinderBlock(Block.Properties.of()
                    .strength(1.5f)
                    .isRedstoneConductor((blockState, blockGetter, blockPos) -> false)
                    .forceSolidOff()
                    .noOcclusion()));

    public static final RegSupplier<BlockEntityType<ViewFinderBlockEntity>> VIEWFINDER_TILE = RegHelper.registerBlockEntityType(
            res("viewfinder"), ViewFinderBlockEntity::new, VIEWFINDER);

    public static final RegSupplier<MenuType<ViewFinderMenu>> VIEWFINDER_MENU = RegHelper.registerMenuType(
            res("viewfinder"), ViewFinderMenu::create);

    public static final RegSupplier<Block> PROJECTOR = RegHelper.registerBlockWithItem(res("projector"),
            () -> new ProjectorBlock(Block.Properties.of()
                    .sound(SoundType.STONE)
                    .mapColor(MapColor.STONE)
                    .strength(8f)
                    .isRedstoneConductor((blockState, blockGetter, blockPos) -> false)));

    public static final RegSupplier<BlockEntityType<ProjectorBlockEntity>> PROJECTOR_TILE = RegHelper.registerBlockEntityType(
            res("projector"), ProjectorBlockEntity::new, PROJECTOR);

    public static final RegSupplier<Block> MIRROR = RegHelper.registerBlockWithItem(res("mirror"),
            () -> new MirrorBlock(Block.Properties.of()
                    .sound(SoundType.GLASS)
                    .mapColor(MapColor.METAL)
                    .strength(0.3f)
                    .noOcclusion()), new Item.Properties().rarity(Rarity.RARE));

    public static final RegSupplier<BlockEntityType<MirrorBlockEntity>> MIRROR_TILE = RegHelper.registerBlockEntityType(
            res("mirror"), MirrorBlockEntity::new, MIRROR);

    public static final RegSupplier<WaveGateBlock> WAVE_GATE =
            RegHelper.registerBlockWithItem(VistaMod.res("wave_gate"), //wideband reciver, wideband listener, signal harvester
                    () -> new WaveGateBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLESTONE)));

    public static final RegSupplier<BlockEntityType<WaveGateBlockEntity>> WAVE_GATE_TILE =
            RegHelper.registerBlockEntityType(VistaMod.res("wave_gate"),
                    WaveGateBlockEntity::new,
                    WAVE_GATE);

    public static final Supplier<CassetteItem> CASSETTE = RegHelper.registerItem(res("cassette"),
            () -> new CassetteItem(new Item.Properties()
                    .rarity(Rarity.RARE)
                    .stacksTo(1)));

    public static final Supplier<HollowCassetteItem> HOLLOW_CASSETTE = RegHelper.registerItem(res("hollow_cassette"),
            () -> new HollowCassetteItem(new Item.Properties()
                    .rarity(Rarity.RARE)
                    .stacksTo(1)));

    public static final Supplier<BurnedCassetteItem> BURNED_CASSETTE = RegHelper.registerItem(res("burned_cassette"),
            () -> new BurnedCassetteItem(new Item.Properties()
                    .rarity(Rarity.RARE)
                    .stacksTo(1)));

    public static final Supplier<DataComponentType<String>> URL_COMPONENT = RegHelper.registerDataComponent(
            res("url"), () ->
                    DataComponentType.<String>builder()
                            .persistent(Codec.STRING)
                            .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                            .build());

    public static final Supplier<DataComponentType<PictureTapeContent>> PICTURE_TAPE_CONTENT = RegHelper.registerDataComponent(
            res("picture_tape"), () ->
                    DataComponentType.<PictureTapeContent>builder()
                            .persistent(PictureTapeContent.CODEC)
                            .networkSynchronized(PictureTapeContent.STREAM_CODEC)
                            .build());

    public static final Supplier<PictureTapeItem> PICTURE_TAPE = RegHelper.registerItem(res("picture_tape"),
            () -> new PictureTapeItem(new Item.Properties()
                    .stacksTo(1)
                    .component(PICTURE_TAPE_CONTENT.get(), PictureTapeContent.EMPTY)));

    public static final Supplier<MenuType<PictureTapeMenu>> PICTURE_TAPE_MENU = RegHelper.registerMenuType(
            res("picture_tape"), PictureTapeMenu::fromBuffer);


    public static final Supplier<DataComponentType<UUID>> LINKED_FEED_COMPONENT = RegHelper.registerDataComponent(
            res("linked_feed"), () ->
                    DataComponentType.<UUID>builder()
                            .persistent(UUIDUtil.CODEC)
                            .networkSynchronized(UUIDUtil.STREAM_CODEC)
                            .build());

    public static final Supplier<DataComponentType<Holder<CassetteTape>>> CASSETTE_TAPE_COMPONENT = RegHelper.registerDataComponent(
            res("cassette_tape"), () ->
                    DataComponentType.<Holder<CassetteTape>>builder()
                            .persistent(RegistryFixedCodec.create(VistaMod.CASSETTE_TAPE_REGISTRY_KEY))
                            .networkSynchronized(ByteBufCodecs.holderRegistry(VistaMod.CASSETTE_TAPE_REGISTRY_KEY))
                            .build());

    public static final IAttachmentType<Boolean, EnderMan> ENDERMAN_CAP = RegHelper.registerDataAttachment(
            res("angered_from_tv"),
            () -> RegHelper.AttachmentBuilder.create(() -> Boolean.FALSE).persistent(Codec.BOOL),
            EnderMan.class
    );

    public static final Supplier<LootItemConditionType> TV_ENDERMAN_CONDITION = RegHelper.registerLootCondition(
            VistaMod.res("angered_from_tv"), () -> AngeredFromTvCondition.CODEC
    );

    public static final RegSupplier<SoundEvent> CASSETTE_INSERT_SOUND = RegHelper.registerSound(res("block.television.insert"));
    public static final RegSupplier<SoundEvent> CASSETTE_EJECT_SOUND = RegHelper.registerSound(res("block.television.eject"));
    public static final RegSupplier<SoundEvent> CASSETTE_LINK_SOUND = RegHelper.registerSound(res("item.hollow_cassette.link"));
    public static final RegSupplier<SoundEvent> TV_STATIC_SOUND = RegHelper.registerSound(res("block.television.static"));
    public static final RegSupplier<SoundEvent> TV_TURN_ON_SOUND = RegHelper.registerSound(res("block.television.turn_on"));
    public static final RegSupplier<SoundEvent> TV_TURN_OFF_SOUND = RegHelper.registerSound(res("block.television.turn_off"));
    public static final RegSupplier<SoundEvent> SOJOURN_DISC_SOUND = RegHelper.registerSound(res("music_disc.sojourn"));
    public static final RegSupplier<SoundEvent> TV_SPEAKER_SOUND = RegHelper.registerSound(res("block.television.speaker"));
    public static final Supplier<SimpleParticleType> SUSPENDED_DUST = RegHelper.registerParticle(res("suspended_dust"));

    public static final HolderRef<JukeboxSong> SOJOURN_DISC_SONG = HolderRef.of(
            res("sojourn"), Registries.JUKEBOX_SONG);
    public static final int STATIC_SOUND_DURATION = 4 * 20; //4 seconds

    public static final Supplier<LootItemFunctionType<CassetteTapeLootFunction>> CASSETTE_TAPE_LOOT_FUNCTION =
            RegHelper.registerLootFunction(res("random_tape"), CassetteTapeLootFunction.CODEC);

    public static final TagKey<CassetteTape> SUPPORTER_TAPES_TAG = TagKey.create(
            CASSETTE_TAPE_REGISTRY_KEY, res("supporter_tapes"));

    public static final TagKey<Item> GLASS_PANES_TAG = TagKey.create(
            Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "glass_panes"));

    public static final TagKey<Item> VIEW_FINDER_LENSES_TAG = TagKey.create(Registries.ITEM, res("view_finder_lenses"));

    public static final TagKey<Item> PICTURE_TAPE_BLACKLIST_TAG = TagKey.create(Registries.ITEM, res("picture_tape_blacklist"));

    public static final TagKey<Block> TV_SPEAKERS_TAG = TagKey.create(Registries.BLOCK, res("tv_speakers"));

    public static final TagKey<EntityType<?>> CANT_SEE_THROUGH_MIRROR = TagKey.create(
            Registries.ENTITY_TYPE, res("cant_see_through_mirror"));

    public static final TagKey<EntityType<?>> CANT_SEE_THROUGH_TV = TagKey.create(
            Registries.ENTITY_TYPE, res("cant_see_through_tv"));

    public static final Supplier<Item> SOJOURN_MUSIC_DISC = RegHelper.registerItem(res("music_disc_sojourn"),
            () -> new Item(new Item.Properties()
                    .jukeboxPlayable(SOJOURN_DISC_SONG.getKey())
                    .stacksTo(1).rarity(Rarity.RARE)));

    public static final Supplier<Item> CRYSTALLINE = RegHelper.registerItem(res("crystalline"),
            () -> new Item(new Item.Properties()
                    .rarity(Rarity.RARE)
                    .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)));

    public static void init() {
        if (CompatHandler.IRIS) {
            VistaMod.LOGGER.error("IRIS mod detected. Vista WILL have visual issues and degraded performance. This is not something that I can fix and happens even with shaderpacks off. Trust me I tried but it's inherently due to how Iris was made and should be handled there.");
        }


        //named cassettr name the video on screen ontop left

        //turn on animation independent of texture size
        //TODO: alex mobs shaders compat
        //TODO: check panes not working for some
        //night vision and ctr effects for view finders
        //check update rate when multiple view finders are queried
        //change view distance based off fov
        //change update rate based off tv size
        //wrech and cannon for when facing same axis
        //pause not working with multiple tvs
        //change update range to be higher!!!
        //aurora with snow and sleeping fox cabin
        //check if view are sections are not duplicated
        //amendments mixed pot not saving on servers
        //divining rod can use maybe has on the block container of a chunk
        //no adjusted frustum causing to clip through blocks when placed next to it
        //turn on sound
        //player holding hands like when using explosure cameera and cannons
        //new cassettes
        //view distance scales with zoom
        //redstone analog powered dependat FOV for projector
        //TODO: make fat away tvs and mirrors that are about to be culled fade to either sky color or black for tvs or just the background color isntead

        CommonConfigs.init();

        ModNetwork.init();
        ModLootOverrides.init();
        CompatHandler.init();

        RegHelper.addItemsToTabsRegistration(VistaMod::addItemsToTabs);
        VistaApi.registerFeedViewers(ServerCameraChunkManager::getTvViewers);

        RegHelper.registerSimpleRecipeCondition(VistaMod.res("flag"),
                s -> switch (s) {
                    case "wave_gate" -> CommonConfigs.isWaveGateCraftable();
                    case "burned_cassette" -> CommonConfigs.isBurnedCassetteCraftable() && !CompatHandler.VISTA_AERO;
                    case "hollow_cassettes" -> CommonConfigs.isCassetteEnabled() && !CompatHandler.VISTA_AERO;
                    default -> CommonConfigs.SPEC.isFeatureEnabled(s);
                });

        if (PlatHelper.getPhysicalSide().isClient()) {
            VistaModClient.init();
            PlatHelper.addReloadableCommonSetup((ra, dataReload) -> {
                // if (!dataReload) CassetteTexturesMaterials.onWorldReload();
            });
        }
    }

    private static final TagKey<Item> C_MUSIC_DISCS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(
            "c", "music_discs"));

    private static void addItemsToTabs(RegHelper.ItemToTabEvent event) {
        boolean ownTab = MOD_TAB != null;
        var redstone = ownTab ? MOD_TAB.getKey() : CreativeModeTabs.REDSTONE_BLOCKS;
        var functional = ownTab ? MOD_TAB.getKey() : CreativeModeTabs.FUNCTIONAL_BLOCKS;
        var tools = ownTab ? MOD_TAB.getKey() : CreativeModeTabs.TOOLS_AND_UTILITIES;

        if (CommonConfigs.isTvEnabled()) {
            event.add(redstone, TV.get());
        }
        if (CommonConfigs.isViewFinderEnabled()) {
            event.add(redstone, VIEWFINDER.get());
        }
        //event.add(CreativeModeTabs.FUNCTIONAL_BLOCKS, PROJECTOR.get());
        if (CommonConfigs.isProjectorEnabled()) {
            event.add(redstone, PROJECTOR.get());
        }
        if (CommonConfigs.isMirrorEnabled()) {
            event.add(functional, MIRROR.get());
        }
        if (CommonConfigs.isWaveGateOn()) {
            if (ownTab || CommonConfigs.isWaveGateCraftable()) {
                event.add(redstone, WAVE_GATE.get());
            } else if (event.getParameters().hasPermissions()) {
                event.add(CreativeModeTabs.OP_BLOCKS, WAVE_GATE.get());
            }
        }
        if (CommonConfigs.isCrystallineEnabled()) {
            if (ownTab) event.add(MOD_TAB.getKey(), CRYSTALLINE.get());
            else {
                event.addAfter(CreativeModeTabs.INGREDIENTS, (i) -> i.is(Items.NAUTILUS_SHELL), CRYSTALLINE.get());
            }
        }
        if (ownTab) {
            event.add(tools, SOJOURN_MUSIC_DISC.get());
        } else {
            event.addAfter(tools, i -> i.is(C_MUSIC_DISCS), SOJOURN_MUSIC_DISC.get());
        }

        if (CommonConfigs.isPictureTapeEnabled()) {
            event.add(tools, PICTURE_TAPE.get());
        }
        if (CommonConfigs.isCassetteEnabled()) {
            CreativeModeTab.ItemDisplayParameters parameters = event.getParameters();
            for (var v : parameters.holders().lookupOrThrow(CASSETTE_TAPE_REGISTRY_KEY).listElements().toList()) {
                if (v.is(SUPPORTER_TAPES_TAG)) continue;
                ItemStack stack = CASSETTE.get().getDefaultInstance();
                stack.set(CASSETTE_TAPE_COMPONENT.get(), v);
                event.add(tools, stack);
            }
            if (!CompatHandler.VISTA_AERO) event.add(tools, HOLLOW_CASSETTE.get());
        }
        if (CommonConfigs.BURNED_CASSETTE_ENABLED.get()) {
            if (ownTab || CommonConfigs.isBurnedCassetteCraftable()) {
                event.add(tools, BURNED_CASSETTE.get());
            } else if (event.getParameters().hasPermissions()) {
                event.add(CreativeModeTabs.OP_BLOCKS, BURNED_CASSETTE.get());
            }
        }

        CompatHandler.addItemsToTabs(event);
    }

    @EventCalled
    public static void addEntityGoal(Entity entity, ServerLevel serverLevel) {
        if (entity instanceof EnderMan man) {
            EndermanFreezeWhenLookedAtThroughTVGoal task = new EndermanFreezeWhenLookedAtThroughTVGoal(man);
            man.goalSelector.addGoal(1, task);
        }
    }


    public static boolean isFunny() {
        return (CompatHandler.SUPPLEMENTARIES && SuppCompat.isFunny());
    }

    //TODO: move logic out of here
    public static void onPlayerLoggedIn(ServerPlayer sp) {
        NetworkHelper.sendToClientPlayer(sp, new ClientBoundSyncExtraChunksPacket(new ExtraChunkViewData()));
    }

    public static void onServerPlayerTick(ServerPlayer p) {
        ServerCameraChunkManager.onServerPlayerTick(p);

    }
}
