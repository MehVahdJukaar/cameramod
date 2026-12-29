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

    private static final Map<ServerLevel, Changes> CHANGES = new WeakHashMap<>();

    public static void markChanged(Level level, BlockPos pos) {
        if (CompatHandler.VISTA_AERO && level instanceof ServerLevel sl) {
            getOrScheduleChanges(sl).positions.add(pos.immutable());
        }
    }

    //for consumers that move around
    public static void markChanged(Level level, ICableConsumer consumer) {
        if (CompatHandler.VISTA_AERO && level instanceof ServerLevel sl) {
            getOrScheduleChanges(sl).consumers.add(consumer);
        }
    }

    // all private below


    private static Changes getOrScheduleChanges(ServerLevel level) {
        return CHANGES.computeIfAbsent(level, l -> {
            MinecraftServer server = l.getServer();
            server.tell(new TickTask(server.getTickCount(), () -> update(l)));
            return new Changes(new HashSet<>(), new LinkedHashSet<>());
        });
    }

    //flush changes and update
    private static void update(ServerLevel level) {
        Changes changes = CHANGES.remove(level);
        if (changes == null) return;

        Map<BlockPos, Network> networks = new HashMap<>();
        Set<ICableConsumer> receivers = changes.consumers;
        for (BlockPos pos : changes.positions) {
            //removing a node could split the network so start from every side
            addReceiversAt(level, pos, networks, receivers);
            for (Direction dir : Direction.values()) {
                addReceiversAt(level, pos.relative(dir), networks, receivers);
            }
        }

        for (ICableConsumer r : receivers) {
            Map<UUID, CableSignal> signals = new TreeMap<>();
            collectReceiverInputs(level, r, networks, signals);
            r.setCableChannels(new ArrayList<>(signals.values()));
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

    private static void collectReceiverInputs(ServerLevel level, ICableConsumer r, Map<BlockPos, Network> networks,
                                              Map<UUID, CableSignal> out) {
        for (BlockPos tile : r.getPossibleCablePositions()) {
            if (!level.isLoaded(tile)) continue;

            BlockState tileState = level.getBlockState(tile);
            if (tileState.getBlock() instanceof ICableNode node) {
                float strength = node.getConnectionStrength(level, tile, tileState, r.getReceiverPos());
                addSignalsFromNode(level, tile, strength, networks, out);
                continue;
            }
            for (Direction dir : Direction.values()) {
                BlockPos side = tile.relative(dir);
                if (!level.isLoaded(side)) continue;

                BlockState state = level.getBlockState(side);
                if (state.getBlock() instanceof ICableNode node) {
                    if (node.canConnectFrom(level, side, state, tile)) {
                        addSignalsFromNode(level, side, 1, networks, out);
                    }
                } else if (getDevice(level, side, state) instanceof ICableSource source) {
                    addSignals(source, 1, out);
                }
            }
        }
    }

    private static void addSignalsFromNode(ServerLevel level, BlockPos node, float nodeStrength, Map<BlockPos, Network> networks,
                                           Map<UUID, CableSignal> out) {
        Network network = getNetwork(level, node, networks);
        Map<BlockPos, Float> strength;
        if (network.atLeastOneDeviceHasPoorConnection()) {
            strength = getStrengthFrom(level, node);
        } else {
            strength = Map.of();
        }
        for (BlockPos p : network.devices()) {
            if (getDevice(level, p, level.getBlockState(p)) instanceof ICableSource source) {
                addSignals(source, Math.min(nodeStrength, strength.getOrDefault(p, 1f)), out);
            }
        }
    }

    private static void addSignals(ICableSource source, float strength, Map<UUID, CableSignal> out) {
        List<CableChannel> channels = new ArrayList<>();
        source.addChannels(channels);
        for (CableChannel c : channels) {
            CableSignal old = out.get(c.id());
            if (old == null || old.strength() < strength) {
                out.put(c.id(), new CableSignal(c, strength));
            }
        }
    }

    private static Network getNetwork(ServerLevel level, BlockPos start, Map<BlockPos, Network> networks) {
        Network cached = networks.get(start);
        if (cached != null) return cached;

        Set<BlockPos> nodes = new HashSet<>();
        Set<BlockPos> devices = new LinkedHashSet<>();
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
                if (!level.isLoaded(p)) continue;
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

        Network network = new Network(devices, weak);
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

    private record Changes(Set<BlockPos> positions, Set<ICableConsumer> consumers) {
    }

    private record Network(Set<BlockPos> devices, boolean atLeastOneDeviceHasPoorConnection) {
    }

}
