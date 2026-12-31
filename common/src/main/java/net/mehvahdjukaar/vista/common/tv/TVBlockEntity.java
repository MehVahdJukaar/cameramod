package net.mehvahdjukaar.vista.common.tv;

import net.mehvahdjukaar.candlelight.api.VirtualOverride;
import net.mehvahdjukaar.moonlight.api.block.ItemDisplayTile;
import net.mehvahdjukaar.moonlight.api.integration.SableCompat;
import net.mehvahdjukaar.moonlight.api.platform.PlatHelper;
import net.mehvahdjukaar.moonlight.api.util.Utils;
import net.mehvahdjukaar.moonlight.api.util.math.MthUtils;
import net.mehvahdjukaar.moonlight.api.util.math.Vec2i;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.VistaModClient;
import net.mehvahdjukaar.vista.VistaPlatStuff;
import net.mehvahdjukaar.vista.api.ITvAccess;
import net.mehvahdjukaar.vista.api.ITvCassette;
import net.mehvahdjukaar.vista.api.VideoContent;
import net.mehvahdjukaar.vista.api.VistaClientApi;
import net.mehvahdjukaar.vista.api.client.IVideoSource;
import net.mehvahdjukaar.vista.client.video_source.IdleVideoSources;
import net.mehvahdjukaar.vista.common.ScreenRect;
import net.mehvahdjukaar.vista.common.cable.CableChannel;
import net.mehvahdjukaar.vista.common.cable.CableNetwork;
import net.mehvahdjukaar.vista.common.cable.CableSignal;
import net.mehvahdjukaar.vista.common.cable.ICableConsumer;
import net.mehvahdjukaar.vista.common.chunk_tracking.ServerCameraChunkManager;
import net.mehvahdjukaar.vista.common.mob_gaze.TVEndermanLook;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeContent;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeMaps;
import net.mehvahdjukaar.vista.configs.ClientConfigs;
import net.mehvahdjukaar.vista.configs.CommonConfigs;
import net.mehvahdjukaar.vista.integration.CompatHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class TVBlockEntity extends ItemDisplayTile implements ICableConsumer, ITvAccess {

    //ohms, per screen. same as a tfmg light bulb
    public static final int TFMG_RESISTANCE = 400;

    private static final UUID CASSETTE_CHANNEL = new UUID(0, 0);
    private static final UUID DISPLAY_LINK_CHANNEL = new UUID(0, 1);
    private static final int NOISE_STEPS = 16;

    private boolean paused = false;
    private int videoPlaybackTicks = 0;
    private boolean showsTime = false;
    private int lastSentMapFrame = -1;
    private VideoContent content = VideoContent.NONE;
    private List<CableSignal> cableSignals = List.of();
    @Nullable
    private CableChannel linkedChannel;
    @Nullable
    private BlockPos linkPos;
    @Nullable
    private UUID tunedChannel;
    private int currentSignalNoise = 0;

    //client, I think
    private IVideoSource videoSource = IVideoSource.EMPTY;

    private Vec2i connectedTvsAmount = Vec2i.ONE;

    public final IntAnimationState fadeAnimation = new IntAnimationState(3, 9);
    public final IntAnimationState signalNoiseAnimation = new IntAnimationState(NOISE_STEPS, NOISE_STEPS);
    public final TVEndermanLook endermanLook = new TVEndermanLook();
    private boolean wasScreenOn = false;
    private boolean wasPlayingMusic = false;
    private boolean hasEnergy = false;
    private boolean hasSpeaker = false;

    public Object energyCap = null;

    public TVBlockEntity(BlockPos pos, BlockState state) {
        this(VistaMod.TV_TILE.get(), pos, state);
    }

    protected TVBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.wasScreenOn = this.isPowered();
    }

    @Override
    public void saveAdditional(CompoundTag compound, HolderLookup.Provider registries) {
        super.saveAdditional(compound, registries);
        compound.putInt("ConnectionWidth", connectedTvsAmount.x());
        compound.putInt("ConnectionHeight", connectedTvsAmount.y());
        compound.putBoolean("Paused", paused);
        compound.putInt("VideoPlaybackTicks", videoPlaybackTicks);
        compound.putBoolean("ShowsTime", showsTime);
        compound.putBoolean("HasEnergy", hasEnergy);
        compound.putBoolean("HasSpeaker", hasSpeaker);
        compound.putInt("SignalNoise", currentSignalNoise);
        if (!cableSignals.isEmpty()) {
            compound.put("CableChannels", CableSignal.CODEC.listOf()
                    .encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), cableSignals).getOrThrow());
        }
        if (tunedChannel != null) {
            compound.putUUID("TunedChannel", tunedChannel);
        }
        if (linkedChannel != null && linkPos != null) {
            compound.put("LinkPos", NbtUtils.writeBlockPos(linkPos));
            compound.put("LinkedChannel", CableChannel.CODEC
                    .encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), linkedChannel).getOrThrow());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (!tag.contains("ConnectionHeight")) {
            int w = tag.getInt("ConnectionWidth");
            this.connectedTvsAmount = new Vec2i(w, w);
        } else {
            this.connectedTvsAmount = new Vec2i(Math.max(1, tag.getInt("ConnectionWidth")),
                    Math.max(1, tag.getInt("ConnectionHeight")));
        }
        this.paused = tag.getBoolean("Paused");
        this.videoPlaybackTicks = tag.getInt("VideoPlaybackTicks");
        this.showsTime = tag.getBoolean("ShowsTime");
        this.hasEnergy = tag.getBoolean("HasEnergy");
        this.hasSpeaker = tag.getBoolean("HasSpeaker");
        this.currentSignalNoise = tag.getInt("SignalNoise");
        this.cableSignals = !tag.contains("CableChannels") ? List.of() : CableSignal.CODEC.listOf()
                .parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("CableChannels"))
                .result().orElse(List.of());
        this.tunedChannel = tag.hasUUID("TunedChannel") ? tag.getUUID("TunedChannel") : null;
        this.linkPos = NbtUtils.readBlockPos(tag, "LinkPos").orElse(null);
        this.linkedChannel = linkPos == null ? null : CableChannel.CODEC
                .parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("LinkedChannel"))
                .result().orElse(null);
        if (this.refreshContent() && level != null && level.isClientSide) {
            this.recreateVideoSource();
        }
    }

    @Override
    public Level getTvLevel() {
        return this.getLevel();
    }

    @Override
    public String getScreenId() {
        return String.valueOf(worldPosition.asLong());
    }

    @Override
    public BlockEntity asBlockEntity() {
        return this;
    }

    @Override
    public IntAnimationState getFadeAnimation() {
        return fadeAnimation;
    }

    @Override
    public IntAnimationState getNoiseAnimation(float partialTick) {
        IntAnimationState look = endermanLook.animation;
        if (signalNoiseAnimation.getValue(partialTick) > look.getValue(partialTick)) {
            return signalNoiseAnimation;
        }

        return look;
    }

    public boolean showsTime() {
        return showsTime;
    }

    public void setShowsTime(boolean showsTime) {
        this.showsTime = showsTime;
        setChanged();
    }

    @NotNull
    public IVideoSource getVideoSource() {
        if (!this.hasEnergy()) return IdleVideoSources.NO_ENERGY;
        return videoSource;
    }

    public Vec2i getConnectedCount() {
        return connectedTvsAmount;
    }

    public void setConnectionSize(Vec2i size) {
        this.connectedTvsAmount = size;
        this.markCablesChanged();
    }

    @Override
    public void setCableChannels(List<CableSignal> signals) {
        List<CableChannel> oldChannels = cableSignals.stream().map(CableSignal::channel).toList();
        this.cableSignals = signals;
        if (!signals.stream().map(CableSignal::channel).toList().equals(oldChannels)) {
            this.setChanged();
        }
        this.updateSignalNoise();
    }

    //bad. darn display linksskip  antenna. TODO: rethink, maybe connect to antennas
    public void setLinkedContent(@Nullable BlockPos source, VideoContent content) {
        this.linkPos = source;
        CableChannel channel = content == VideoContent.NONE ? null : new CableChannel(DISPLAY_LINK_CHANNEL, content);
        if (!Objects.equals(channel, linkedChannel)) {
            this.linkedChannel = channel;
            this.setChanged();
        }
    }


    private void updateSignalNoise() {
        CableSignal tuned = getTunedSignal();
        int noise;
        if (tuned == null) {
            noise = 0;
        } else {
            noise = Math.round((1 - tuned.strength()) * NOISE_STEPS);
        }
        if (noise != currentSignalNoise) {
            this.currentSignalNoise = noise;
            level.blockEntityChanged(worldPosition);
            //a full update would restart the video
            level.blockEvent(worldPosition, getBlockState().getBlock(), 2, noise);
        }
    }

    public void onSignalNoiseEvent(int noise) {
        this.currentSignalNoise = noise;
    }

    //our own cassette is a channel only we can see
    private List<CableSignal> getSignals() {
        VideoContent held = VideoContent.of(this.getDisplayedItem());
        if (held == VideoContent.NONE && linkedChannel == null) {
            return cableSignals;
        }

        List<CableSignal> signals = new ArrayList<>();
        if (held != VideoContent.NONE) {
            signals.add(new CableSignal(new CableChannel(CASSETTE_CHANNEL, held), 1));
        }
        if (linkedChannel != null) {
            signals.add(new CableSignal(linkedChannel, 1));
        }
        signals.addAll(cableSignals);
        return signals;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        //a new cassette plays right away
        if (!stack.isEmpty()) {
            this.tunedChannel = null;
        }
        super.setItem(slot, stack);
    }

    protected void markCablesChanged() {
        if (level == null || level.isClientSide) return;
        for (BlockPos tile : this.getPossibleCablePositions()) {
            CableNetwork.markChanged(level, tile);
        }
    }

    @Override
    public BlockPos getReceiverPos() {
        return worldPosition;
    }

    @Override
    public List<BlockPos> getPossibleCablePositions() {
        Direction facing = this.getBlockState().getValue(TVBlock.FACING);
        List<BlockPos> tiles = new ArrayList<>();
        for (int x = 0; x < connectedTvsAmount.x(); x++) {
            for (int y = 0; y < connectedTvsAmount.y(); y++) {
                tiles.add(MthUtils.relativePos(worldPosition, facing, x, y, 0));
            }
        }
        return tiles;
    }

    @Nullable
    private CableSignal getTunedSignal() {
        // if (cableChannels.isEmpty()) return null;
        List<CableSignal> signals = getSignals();
        if (tunedChannel == null) {
            return signals.isEmpty() ? null : signals.getFirst();
        }
        for (CableSignal f : signals) {
            if (f.channel().id().equals(tunedChannel)) {
                return f;
            }
        }
        return null;
    }

    private void cycleChannel(Player player) {
        List<CableSignal> signals = getSignals();
        int next = (signals.indexOf(getTunedSignal()) + 1) % signals.size();
        UUID id = signals.get(next).channel().id();
        //null so ejecting it falls back to cables
        this.tunedChannel = (id.equals(CASSETTE_CHANNEL)) ? null : id;
        this.setChanged();
        level.playSound(null, worldPosition, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.6f, 1.4f);
        player.displayClientMessage(Component.translatable("message.vista.television.channel",
                next + 1, signals.size()), true);
    }

    @Nullable
    public UUID getTunedChannelId() {
        return this.tunedChannel;
    }

    public void setTunedChannelId(@Nullable UUID id) {
        this.tunedChannel = id;
        this.setChanged();
    }

    public boolean isPaused() {
        return paused;
    }

    private void tickNearbyDancers(boolean playing) {
        boolean playingMusic = playing && this.videoSource.isPlayingMusic(this);
        if (playingMusic != this.wasPlayingMusic || (playingMusic && level.getGameTime() % 20 == 0)) {
            VistaModClient.notifyNearbyDancers(this, playingMusic);
        }
        this.wasPlayingMusic = playingMusic;
    }

    public boolean isPowered() {
        return getBlockState().getValue(TVBlock.POWER_STATE).isOn();
    }

    public boolean isPlaying() {
        return isPowered() && !paused && hasEnergy();
    }

    @Override
    public SoundEvent getAddItemSound() {
        return VistaMod.CASSETTE_INSERT_SOUND.get();
    }

    @Override
    protected Component getDefaultName() {
        return Component.literal("tv");
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return true;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return true;
    }

    @Override
    public boolean canPlaceItem(int index, ItemStack stack) {
        return !CompatHandler.VISTA_AERO && stack.getItem() instanceof ITvCassette;
    }


    @Override
    public void serverSideUpdateWhenChanged(HolderLookup.Provider registries) {
        super.serverSideUpdateWhenChanged(registries);

        for (BlockPos tile : this.getPossibleCablePositions()) {
            level.updateNeighbourForOutputSignal(tile, this.getBlockState().getBlock());
        }

        if (this.refreshContent()) {
            this.paused = false;
            this.videoPlaybackTicks = 0;
        }
        this.updateSignalNoise();
    }

    @Override
    public void clientSideUpdateWhenChanged(HolderLookup.Provider registries) {
        super.clientSideUpdateWhenChanged(registries);
        this.refreshContent();
        this.recreateVideoSource();
        this.videoPlaybackTicks = 0;
    }

    private void recreateVideoSource() {
        this.videoSource.updateAudio(this, false);
        this.videoSource = VistaClientApi.createVideoSource(this.content);
    }

    public ItemInteractionResult interactWithPlayerItem(Player player, InteractionHand handIn, ItemStack stack, int slot, BlockHitResult hit) {

        boolean powered = isPowered();
        ItemStack current = this.getDisplayedItem();
        boolean isEmpty = current.isEmpty();

        if (stack.is(Items.CLOCK)) {
            this.showsTime = !this.showsTime;
            this.setChanged();
            return ItemInteractionResult.sidedSuccess(this.level.isClientSide);
        }

        List<CableSignal> signals = getSignals();
        boolean manyChannels = signals.size() > 1;
        boolean switchesChannel = (manyChannels || isEmpty && !signals.isEmpty()) &&
                !player.isSecondaryUseActive() && !canPlaceItem(0, stack);
        if (switchesChannel) {
            if (!level.isClientSide) {
                cycleChannel(player);
            }
            return ItemInteractionResult.sidedSuccess(this.level.isClientSide);
        }

        //toggle pause
        //plain clicks change channel here so sneaking has to eject
        //TODO: remove config and streamline all
        boolean pauseClick = !manyChannels && (player.isSecondaryUseActive() != CommonConfigs.TV_SNEAK_TO_EJECT.get());
        if (isEmpty) {
            //nothing to eject, sneaking always pauses
            pauseClick = !signals.isEmpty() && player.isSecondaryUseActive();
        }
        if (pauseClick) {
            if (powered) {
                this.paused = !this.paused;
                this.setChanged();
                return ItemInteractionResult.sidedSuccess(this.level.isClientSide);
            }
            if (!isEmpty && CommonConfigs.TV_SNEAK_TO_EJECT.get()) {
                return ItemInteractionResult.CONSUME;
            }
        }

        if (!isEmpty && (canPlaceItem(0, stack) || stack.isEmpty())) {
            level.playSound(player, worldPosition, VistaMod.CASSETTE_EJECT_SOUND.get(),
                    SoundSource.BLOCKS, 1, 1);
            //pop current
            Vec3 vec3 = hit.getLocation().add(new Vec3(hit.getDirection().step().mul(0.5f)));

            ItemStack itemStack2 = current.copy();
            ItemEntity itemEntity = new ItemEntity(this.level, vec3.x(), vec3.y(), vec3.z(), itemStack2);
            itemEntity.setDefaultPickUpDelay();
            this.level.addFreshEntity(itemEntity);
            this.clearContent();
            this.setChanged();
            return ItemInteractionResult.sidedSuccess(this.level.isClientSide);
        }

        //add item

        var result = super.interactWithPlayerItem(player, handIn, stack, slot);
        if (result.consumesAction() && isEmpty && powered &&
                connectedTvsAmount.lengthSquared() >= 9 &&
                player instanceof ServerPlayer sp) {
            //advancement
            Utils.awardAdvancement(sp, VistaMod.CINEMA_ADVANCEMENT);
        }
        return result;
    }

    public int getPlaybackTicks() {
        return videoPlaybackTicks;
    }

    public void restorePlayback(int ticks, boolean paused) {
        this.videoPlaybackTicks = ticks;
        this.paused = paused;
        this.setChanged();
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        if (level.isClientSide) {
            this.recreateVideoSource();
        }
        if (PlatHelper.getPlatform().isFabric()) {
            ServerCameraChunkManager.trackTv(this);
            this.markCablesChanged();
        }
    }

    @VirtualOverride("neoforge")
    public void onLoad() {
        ServerCameraChunkManager.trackTv(this);
        this.markCablesChanged();
    }

    @VirtualOverride("neoforge")
    public void onChunkUnloaded() {
        ServerCameraChunkManager.untrackTv(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        ServerCameraChunkManager.untrackTv(this);
        if (level.isClientSide) {
            this.videoSource.updateAudio(this, false);
            this.tickNearbyDancers(false);
        }
    }

    public void onNeighborChanged(BlockPos neighborPos) {
        if (level.getBlockState(neighborPos).is(VistaMod.TV_SPEAKERS_TAG)) setHasSpeaker(true);
        else if (hasSpeaker) refreshSpeaker();
    }

    public boolean hasSpeaker() {
        return hasSpeaker;
    }

    public void refreshSpeaker() {
        setHasSpeaker(isNextToSpeaker());
    }

    private void setHasSpeaker(boolean hasSpeaker) {
        if (this.hasSpeaker != hasSpeaker) {
            this.hasSpeaker = hasSpeaker;
            this.setChanged();
        }
    }

    public AABB getScreenBlocksBox() {
        Direction facing = this.getBlockState().getValue(TVBlock.FACING);
        BlockPos farCorner = MthUtils.relativePos(worldPosition, facing, connectedTvsAmount.x() - 1, connectedTvsAmount.y() - 1, 0);
        return new AABB(worldPosition).minmax(new AABB(farCorner));
    }

    public BlockPos getNearestScreenTile(Vec3 pos) {
        Direction facing = this.getBlockState().getValue(TVBlock.FACING);
        BlockPos nearest = worldPosition;
        double nearestDist = Double.MAX_VALUE;
        for (int x = 0; x < connectedTvsAmount.x(); x++) {
            for (int y = 0; y < connectedTvsAmount.y(); y++) {
                BlockPos tile = MthUtils.relativePos(worldPosition, facing, x, y, 0);
                double dist = tile.distToCenterSqr(pos);
                if (dist < nearestDist) {
                    nearestDist = dist;
                    nearest = tile;
                }
            }
        }
        return nearest;
    }

    private boolean isNextToSpeaker() {
        Direction facing = this.getBlockState().getValue(TVBlock.FACING);
        for (int x = 0; x < connectedTvsAmount.x(); x++) {
            for (int y = 0; y < connectedTvsAmount.y(); y++) {
                BlockPos tile = MthUtils.relativePos(worldPosition, facing, x, y, 0);
                for (Direction dir : Direction.values()) {
                    if (level.getBlockState(tile.relative(dir)).is(VistaMod.TV_SPEAKERS_TAG)) return true;
                }
            }
        }
        return false;
    }

    public static void onTick(Level world, BlockPos pos, BlockState state, TVBlockEntity tv) {
        boolean powered = tv.isPowered();
        //both sides

        // energy lives on the server only, the client just reads the synced powered flag
        if (!world.isClientSide && CommonConfigs.doesTvConsumeForgeEnergy()) {
            VistaPlatStuff.tickEnergy(tv);
        }
        if (powered) {
            if (!tv.paused) tv.videoPlaybackTicks++;
        } else {
            tv.fadeAnimation.decrement();
            tv.videoPlaybackTicks = 0;
        }

        tv.wasScreenOn = powered;
        if (world.isClientSide) {
            boolean playing = tv.isPlaying();
            tv.videoSource.updateAudio(tv, playing);
            tv.tickNearbyDancers(playing);

            if (powered) {
                if (ClientConfigs.TURN_OFF_EFFECTS.get()) tv.fadeAnimation.increment();
                if (!tv.hasEnergy()) return;
            }
            tv.endermanLook.clientTick();
            tv.signalNoiseAnimation.moveTowards(tv.currentSignalNoise);
        } else {
            BlockPos source = tv.linkPos;
            if (source != null && world.getGameTime() % 20 == 0 && world.isLoaded(source) && world.getBlockEntity(source) == null) {
                tv.setLinkedContent(null, VideoContent.NONE);
            }
            if (!tv.hasEnergy()) return;

            tv.pushSlideshowMaps(world, pos, powered);

            tv.endermanLook.serverTick(world, pos, state);
        }
    }


    public boolean isScreenOn(float partialTicks) {
        return this.wasScreenOn || this.fadeAnimation.getValue(partialTicks) != 0;
    }

    private static final int EDGE_PIXEL_LEN = 4;
    public static final int MIN_SCREEN_PIXEL_SIZE = 16 - EDGE_PIXEL_LEN;
    public static final Vec2i MIN_SCREEN_PIXEL_SIZE_VEC = new Vec2i(MIN_SCREEN_PIXEL_SIZE, MIN_SCREEN_PIXEL_SIZE);

    public Vec2 getScreenBlockCenter() {
        return new Vec2(0.5f * (connectedTvsAmount.x() - 1), 0.5f * (connectedTvsAmount.y() - 1));
    }

    public int getScreenPixelWidth() {
        return Math.max(1, connectedTvsAmount.x()) * 16 - EDGE_PIXEL_LEN;
    }

    public int getScreenPixelHeight() {
        return Math.max(1, connectedTvsAmount.y()) * 16 - EDGE_PIXEL_LEN;
    }

    public Vec2i getScreenPixelSize() {
        return new Vec2i(getScreenPixelWidth(), getScreenPixelHeight());
    }

    public ScreenRect getScreenRect() {
        Direction facing = this.getBlockState().getValue(TVBlock.FACING);
        Vec2 relativeCenter = getScreenBlockCenter();
        Vec3 center = this.getBlockPos().getCenter()
                .add(MthUtils.rotateVec3(new Vec3(relativeCenter.x, relativeCenter.y, 0.5), facing.getOpposite()));
        Vec3 normal = new Vec3(facing.step()).normalize();
        return new ScreenRect(center, normal, getScreenPixelWidth() / 16f, getScreenPixelHeight() / 16f);
    }

    public int getComparatorOutput() {
        ItemStack displayed = this.getDisplayedItem();
        if (displayed.getItem() instanceof ITvCassette tc) return tc.getAnalogSignalStrengthInTv(displayed);
        return 0;
    }

    @Nullable
    public UUID getViewingFeedId() {
        if (this.isPaused() || !isPowered() || !hasEnergy()) {
            return null;
        }
        return content instanceof VideoContent.Live(UUID feedId) ? feedId : null;
    }

    public VideoContent getContent() {
        return content;
    }

    //true if it changed
    private boolean refreshContent() {
        CableSignal signal = getTunedSignal();
        VideoContent current;
        if (signal != null) current = signal.channel().content();
        else current = getSignals().isEmpty() ? VideoContent.NONE : VideoContent.NOISE;

        boolean changed = !current.equals(this.content);
        this.content = current;
        return changed;
    }

    private boolean hasEnergy() {
        return !CommonConfigs.doesTvNeedExternalPower() || hasEnergy;
    }

    public boolean isHasEnergy() {
        return hasEnergy;
    }

    public void setHasEnergy(boolean powered) {
        if (this.hasEnergy != powered) {
            this.hasEnergy = powered;
            this.setChanged();
        }
    }

    private void pushSlideshowMaps(Level level, BlockPos pos, boolean powered) {
        if (!powered || paused || !(level instanceof ServerLevel serverLevel)) {
            lastSentMapFrame = -1;
            return;
        }
        if (!(content instanceof VideoContent.Pictures(PictureTapeContent pictures))) {
            lastSentMapFrame = -1;
            return;
        }
        int count = pictures.size();
        if (count == 0) return;
        int speed = Math.max(1, pictures.playbackSpeed());
        int frame = (videoPlaybackTicks / speed) % count;
        if (frame == lastSentMapFrame) return;
        lastSentMapFrame = frame;
        for (ServerPlayer sp : serverLevel.players()) {
            if (sp.blockPosition().distSqr(pos) > 96 * 96) continue;
            PictureTapeMaps.sendFrameMaps(sp, pictures, frame);
        }
    }

    @Override
    public Vec3 getSpeakerSourcePos() {
        return SableCompat.projectOutOfSubLevel(level, this.getScreenRect().center());
    }
}
