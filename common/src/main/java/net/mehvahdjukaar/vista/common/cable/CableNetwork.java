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
        Set<ICableReceiver> receivers = new LinkedHashSet<>();
        for (BlockPos pos : dirty) {
            //removing a node could split the network so start from every side
            addReceiversAt(level, pos, networks, receivers);
            for (Direction dir : Direction.values()) {
                addReceiversAt(level, pos.relative(dir), networks, receivers);
            }
        }

        for (ICableReceiver r : receivers) {
            Map<UUID, CableChannel> channels = new TreeMap<>();
            if (collectReceiverInputs(level, r, networks, channels)) {
                r.setCableChannels(new ArrayList<>(channels.values()));
            }
        }
    }

    private static void addReceiversAt(ServerLevel level, BlockPos pos, Map<BlockPos, Network> networks, Set<ICableReceiver> receivers) {
        if (!level.isLoaded(pos)) {
            return;
        }

        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ICableNode) {
            for (BlockPos p : getNetwork(level, pos, networks).devices()) {
                if (getDevice(level, p, level.getBlockState(p)) instanceof ICableReceiver r) {
                    receivers.add(r);
                }
            }
        } else if (getDevice(level, pos, state) instanceof ICableReceiver r) {
            receivers.add(r);
        }
    }

    //false if some of it is unloaded. we keep the old channels then
    private static boolean collectReceiverInputs(ServerLevel level, ICableReceiver r, Map<BlockPos, Network> networks,
                                                 Map<UUID, CableChannel> out) {
        List<CableChannel> found = new ArrayList<>();
        boolean complete = true;
        for (BlockPos tile : r.getCablePositions()) {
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
                    for (BlockPos p : network.devices()) {
                        if (getDevice(level, p, level.getBlockState(p)) instanceof ICableSource source) {
                            source.addChannels(found);
                        }
                    }
                } else if (getDevice(level, side, state) instanceof ICableSource source) {
                    source.addChannels(found);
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
                BlockState other = level.getBlockState(p);
                if (other.getBlock() instanceof ICableNode o) {
                    if ((o.canConnectFrom(level, p, other, pos)) && nodes.add(p)) {
                        queue.add(p);
                    }
                } else {
                    Object be = getDevice(level, p, other);
                    if (be instanceof ICableSource || be instanceof ICableReceiver) {
                        devices.add(p);
                    }
                }
            }
        }

        Network network = new Network(devices, complete);
        for (BlockPos n : nodes) {
            networks.put(n, network);
        }
        return network;
    }

    @Nullable
    private static Object getDevice(Level level, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof ICableDeviceProvider b ?
                b.getCableDevice(level, pos, state) : level.getBlockEntity(pos);
    }

    private record Network(Set<BlockPos> devices, boolean complete) {
    }

}
