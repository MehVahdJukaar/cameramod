package net.mehvahdjukaar.vista.common.sound;


import com.mojang.authlib.GameProfile;
import net.mehvahdjukaar.moonlight.api.platform.network.NetworkHelper;
import net.mehvahdjukaar.moonlight.api.util.FakePlayerManager;
import net.mehvahdjukaar.vista.api.VistaApi;
import net.mehvahdjukaar.vista.configs.CommonConfigs;
import net.mehvahdjukaar.vista.network.ClientBoundViewFinderSoundPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class SoundPacketListener extends ServerGamePacketListenerImpl {

    private static final Map<ResourceKey<Level>, Set<SoundPacketListener>> listenersByDimension = new HashMap<>();

    private final GlobalPos pos;
    private final List<QueuedSound> heard = new ArrayList<>();

    private SoundPacketListener(ServerPlayer fake, GlobalPos pos) {
        super(fake.getServer(), new Connection(PacketFlow.SERVERBOUND), fake,
                CommonListenerCookie.createInitial(fake.getGameProfile(), false));
        this.pos = pos;
    }

    public static SoundPacketListener create(ServerLevel level, BlockPos pos, UUID viewFinderId) {
        //moonlight caches it per level and uuid so a reloaded view finder gets the same one back
        var fake = (ServerPlayer) FakePlayerManager.get(new GameProfile(viewFinderId, "[Vista_ViewFinder]"), level);
        fake.setPos(Vec3.atCenterOf(pos));
        var listener = new SoundPacketListener(fake, GlobalPos.of(level.dimension(), pos));
        listenersByDimension.computeIfAbsent(level.dimension(), k -> new HashSet<>()).add(listener);
        return listener;
    }

    public void remove() {
        Set<SoundPacketListener> set = listenersByDimension.get(pos.dimension());
        if (set != null) {
            set.remove(this);
        }
    }

    public static void clearAll() {
        listenersByDimension.clear();
    }

    public static void onBroadcast(double x, double y, double z, double radius, ResourceKey<Level> dimension, Packet<?> packet) {
        Set<SoundPacketListener> set = listenersByDimension.get(dimension);
        if (set == null || !CommonConfigs.doesViewFinderRecordAudio()) {
            return;
        }
        for (SoundPacketListener l : set) {
            if (l.player.distanceToSqr(x, y, z) < radius * radius) {
                l.send(packet);
            }
        }
    }

    @Override
    public void send(Packet<?> packet) {
        if (packet instanceof ClientboundSoundPacket sp) {
            heard.add(new QueuedSound(sp.getSound(), sp.getVolume(), sp.getPitch(), sp.getSeed()));
        } else if (packet instanceof ClientboundSoundEntityPacket ep) {
            heard.add(new QueuedSound(ep.getSound(), ep.getVolume(), ep.getPitch(), ep.getSeed()));
        }
    }

    @Override
    public void send(Packet<?> packet, @Nullable PacketSendListener sendListener) {
        send(packet);
    }

    @Override
    public void tick() {
    }

    public void sendHeardToWatchers() {
        if (heard.isEmpty()) {
            return;
        }
        var packet = new ClientBoundViewFinderSoundPacket(pos.pos(), List.copyOf(heard));
        heard.clear();
        // whoever has the view finder loaded. other dimensions dont have it on client
        ServerLevel level = player.serverLevel();
        ChunkPos chunk = new ChunkPos(pos.pos());
        List<ServerPlayer> tracking = level.getChunkSource().chunkMap.getPlayers(chunk, false);

        for (ServerPlayer p : level.players()) {
            if (tracking.contains(p) || VistaApi.isSeenThroughExtraView(p, pos.dimension(), chunk.x, chunk.z)) {
                NetworkHelper.sendToClientPlayer(p, packet);
            }
        }
    }
}
