package net.mehvahdjukaar.vista.common.cable;

import net.mehvahdjukaar.vista.integration.CompatHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.*;

//Other mods can add stuff here and use this. normally only vista-aero does
public class CableNetwork {

    private static final Map<ServerLevel, Set<BlockPos>> CHANGED_POSITIONS = new WeakHashMap<>();

    public static void markChanged(Level level, BlockPos pos) {
        if (!CompatHandler.VISTA_AERO || !(level instanceof ServerLevel sl)) {
            return;
        }
        Set<BlockPos> dirty = CHANGED_POSITIONS.computeIfAbsent(sl, l -> new HashSet<>());
        if (dirty.isEmpty()) {
            MinecraftServer server = sl.getServer();
            server.tell(new TickTask(server.getTickCount(), () -> update(sl)));
        }
        dirty.add(pos.immutable());
    }

    // all private below


    //flush changes and update
    private static void update(ServerLevel level) {
        Set<BlockPos> dirty = CHANGED_POSITIONS.remove(level);
        if (dirty == null) return;

        Map<BlockPos, Network> networks = new HashMap<>();
        Set<ICableConsumer> receivers = new LinkedHashSet<>();
        for (BlockPos pos : dirty) {
            //removing a node could split the network so start from every side
            addReceiversAt(level, pos, networks, receivers);
            for (Direction dir : Direction.values()) {
                addReceiversAt(level, pos.relative(dir), networks, receivers);
            }
        }

        for (ICableConsumer r : receivers) {
            Map<UUID, CableChannel> channels = new TreeMap<>();
            Map<UUID, Float> strength = new HashMap<>();
            if (collectReceiverInputs(level, r, networks, channels, strength)) {
                r.setCableChannels(new ArrayList<>(channels.values()));
                r.setChannelStrength(strength);
            }
        }
    }

    private static void addReceiversAt(ServerLevel level, BlockPos pos, Map<BlockPos, Network> networks, Set<ICableConsumer> receivers) {
        if (!level.isLoaded(pos)) {
            return;
        }

        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ICableNode) {
            for (BlockPos p : getNetwork(level, pos, networks).devices()) {
                if (getDevice(level, p, level.getBlockState(p)) instanceof ICableConsumer r) {
                    receivers.add(r);
                }
            }
        } else if (getDevice(level, pos, state) instanceof ICableConsumer r) {
            receivers.add(r);
        }
    }

    //false if some of it is unloaded. we keep the old channels then
    private static boolean collectReceiverInputs(ServerLevel level, ICableConsumer r, Map<BlockPos, Network> networks,
                                                 Map<UUID, CableChannel> out, Map<UUID, Float> outStrength) {
        List<CableChannel> found = new ArrayList<>();
        boolean complete = true;
        for (BlockPos tile : r.getPossibleCablePositions()) {
            for (Direction dir : Direction.values()) {
                BlockPos side = tile.relative(dir);
                if (!level.isLoaded(side)) {
                    complete = false;
                    continue;
                }

                BlockState state = level.getBlockState(side);
                if (state.getBlock() instanceof ICableNode node) {
                    if (!node.canConnectFrom(level, side, state, tile)) {
                        continue;
                    }
                    Network network = getNetwork(level, side, networks);
                    if (!network.complete()) {
                        complete = false;
                    }
                    Map<BlockPos, Float> strength;
                    if (network.atLeastOneDeviceHasPoorConnection()) {
                        strength = getStrengthFrom(level, side);
                    } else {
                        strength = Map.of();
                    }
                    for (BlockPos p : network.devices()) {
                        if (getDevice(level, p, level.getBlockState(p)) instanceof ICableSource source) {
                            int first = found.size();
                            source.addChannels(found);
                            for (CableChannel c : found.subList(first, found.size())) {
                                outStrength.merge(c.id(), strength.getOrDefault(p, 1f), Math::max);
                            }
                        }
                    }
                } else if (getDevice(level, side, state) instanceof ICableSource source) {
                    int first = found.size();
                    source.addChannels(found);
                    for (CableChannel c : found.subList(first, found.size())) {
                        outStrength.put(c.id(), 1f);
                    }
                }
            }
        }
        for (CableChannel c : found) {
            out.putIfAbsent(c.id(), c);
        }
        return complete;
    }

    private static Network getNetwork(ServerLevel level, BlockPos start, Map<BlockPos, Network> networks) {
        Network cached = networks.get(start);
        if (cached != null) return cached;

        Set<BlockPos> nodes = new HashSet<>();
        Set<BlockPos> devices = new LinkedHashSet<>();
        boolean complete = true;
        boolean weak = false;
        List<BlockPos> links = new ArrayList<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        nodes.add(start);
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof ICableNode node)) {
                continue;
            }

            links.clear();
            node.addConnectedPositions(level, pos, state, links);

            for (BlockPos p : links) {
                if (!level.isLoaded(p)) {
                    complete = false;
                    continue;
                }
                if (node.getConnectionStrength(level, pos, state, p) < 1) {
                    weak = true;
                }
                BlockState other = level.getBlockState(p);
                if (other.getBlock() instanceof ICableNode o) {
                    if ((o.canConnectFrom(level, p, other, pos)) && nodes.add(p)) {
                        queue.add(p);
                    }
                } else {
                    Object be = getDevice(level, p, other);
                    if (be instanceof ICableSource || be instanceof ICableConsumer) {
                        devices.add(p);
                    }
                }
            }
        }

        Network network = new Network(devices, complete, weak);
        for (BlockPos n : nodes) {
            networks.put(n, network);
        }
        return network;
    }

    private static Map<BlockPos, Float> getStrengthFrom(ServerLevel level, BlockPos start) {
        Map<BlockPos, Float> strength = new HashMap<>();
        List<BlockPos> links = new ArrayList<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        strength.put(start, 1f);
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof ICableNode node)) {
                continue;
            }


            links.clear();
            node.addConnectedPositions(level, pos, state, links);

            for (BlockPos p : links) {
                if (level.isLoaded(p)) {
                    BlockState other = level.getBlockState(p);
                    if (other.getBlock() instanceof ICableNode o && !o.canConnectFrom(level, p, other, pos)) {
                        continue;
                    }
                    float s = Math.min(strength.get(pos), node.getConnectionStrength(level, pos, state, p));
                    if (s > strength.getOrDefault(p, -1f)) {
                        strength.put(p, s);
                        queue.add(p);
                    }
                }
            }
        }
        return strength;
    }

    @Nullable
    private static Object getDevice(Level level, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof ICableDeviceProvider b ?
                b.getCableDevice(level, pos, state) : level.getBlockEntity(pos);
    }

    private record Network(Set<BlockPos> devices, boolean complete,
                           boolean atLeastOneDeviceHasPoorConnection) {
    }

}
