package net.mehvahdjukaar.vista.common.cable;

import net.mehvahdjukaar.vista.common.connection.IConnectedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class CableNetwork {

    private static final Map<ServerLevel, Set<BlockPos>> CHANGED_POSITIONS = new WeakHashMap<>();

    public static void markChanged(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel sl)) {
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

        Set<BlockPos> visited = new HashSet<>();
        Map<ICableReceiver, Map<UUID, CableChannel>> inputs = new LinkedHashMap<>();
        for (BlockPos pos : dirty) {
            //removing a node could split the network so start from every side
            updateNetworkAt(level, pos, visited, inputs);
            for (Direction dir : Direction.values()) {
                updateNetworkAt(level, pos.relative(dir), visited, inputs);
            }
        }
        inputs.forEach((r, channels) -> r.setCableChannels(new ArrayList<>(channels.values())));
    }

    private static void updateNetworkAt(ServerLevel level, BlockPos pos, Set<BlockPos> visited, Map<ICableReceiver, Map<UUID, CableChannel>> inputs) {
        if (visited.contains(pos) || !level.isLoaded(pos)) return;

        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ICableNode) {
            Set<BlockPos> devices = findConnected(level, pos, visited);
            collectChannels(level, devices, inputs);
        } else {
            ICableReceiver r = getReceiver(level, pos, state);
            if (r != null) {
                inputs.computeIfAbsent(r, k -> new LinkedHashMap<>());
            }
        }
    }

    //returns the things plugged into the network
    private static Set<BlockPos> findConnected(ServerLevel level, BlockPos start, Set<BlockPos> visited) {
        Set<BlockPos> devices = new LinkedHashSet<>();
        List<BlockPos> links = new ArrayList<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof ICableNode node)) {
                continue;
            }

            links.clear();
            node.addLinks(level, pos, state, links);

            for (BlockPos p : links) {
                if (!level.isLoaded(p)) {
                    continue;
                }
                BlockState other = level.getBlockState(p);
                if (other.getBlock() instanceof ICableNode) {
                    if (visited.add(p)) {
                        queue.add(p);
                    }
                } else if (isSourceOrOutput(level, p, other)) {
                    devices.add(p);
                }
            }
        }
        return devices;
    }

    private static boolean isSourceOrOutput(Level level, BlockPos pos, BlockState state) {
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof ICableSource || getReceiver(level, pos, state) != null;
    }

    @Nullable
    private static ICableReceiver getReceiver(Level level, BlockPos pos, BlockState state) {
        BlockEntity be = state.getBlock() instanceof IConnectedBlock cb ?
                cb.findMasterBlockEntity(level, pos, state) : level.getBlockEntity(pos);
        return be instanceof ICableReceiver r ? r : null;
    }

    private static void collectChannels(ServerLevel level, Set<BlockPos> devices, Map<ICableReceiver, Map<UUID, CableChannel>> inputs) {
        List<CableChannel> channels = new ArrayList<>();
        for (BlockPos p : devices) {
            if (level.getBlockEntity(p) instanceof ICableSource source) {
                source.addChannels(channels);
            }
        }

        for (BlockPos p : devices) {
            ICableReceiver r = getReceiver(level, p, level.getBlockState(p));
            if (r == null) continue;
            Map<UUID, CableChannel> map = inputs.computeIfAbsent(r, k -> new LinkedHashMap<>());
            for (CableChannel f : channels) map.putIfAbsent(f.id(), f);
        }
    }
}
