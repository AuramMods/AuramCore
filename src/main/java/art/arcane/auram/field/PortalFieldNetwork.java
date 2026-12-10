package art.arcane.auram.field;

import art.arcane.auram.Auram;
import art.arcane.auram.rf.RfFlow;
import art.arcane.auram.rf.RfNetwork;
import art.arcane.auram.rf.RfState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Delivers independently addressable field snapshots for server-authorized Optics destinations. */
@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class PortalFieldNetwork {
    private static final String VERSION = "1";
    private static final int MAX_REGIONS = 128;
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(ResourceLocation.fromNamespaceAndPath(Auram.MODID, "portal_fields"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .simpleChannel();
    private static final Map<ServerPlayer, Map<Region, SentRf>> WATCHERS = new IdentityHashMap<>();
    private static Consumer<RfFrame> receiver = frame -> {};

    private PortalFieldNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(RfFrame.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RfFrame::write)
                .decoder(RfFrame::read)
                .consumerMainThread((frame, context) -> receiver.accept(frame))
                .add();
    }

    public static void setRfReceiver(Consumer<RfFrame> listener) {
        receiver = listener;
    }

    public static void setPortalViews(ServerPlayer player, Map<ResourceLocation, Set<BlockPos>> destinations) {
        Map<Region, SentRf> previous = WATCHERS.getOrDefault(player, Map.of());
        var current = new LinkedHashMap<Region, SentRf>();
        if (!destinations.isEmpty() && CHANNEL.isRemotePresent(player.connection.connection)) {
            destinations.forEach((dimension, positions) -> {
                for (BlockPos position : positions) {
                    if (current.size() >= MAX_REGIONS) break;
                    var region = Region.at(dimension, position);
                    current.putIfAbsent(region, previous.getOrDefault(region, SentRf.EMPTY));
                }
            });
        }
        for (var entry : previous.entrySet()) {
            if (!current.containsKey(entry.getKey()) && !entry.getValue().edges().isEmpty()) {
                send(player, entry.getKey(), true, List.of(), List.of());
            }
        }
        if (current.isEmpty()) WATCHERS.remove(player);
        else WATCHERS.put(player, current);
    }

    public static boolean hasViews(ServerLevel level) {
        return WATCHERS.entrySet().stream().anyMatch(entry -> watchesLevel(level, entry));
    }

    public static boolean needsRfRoutes(ServerLevel level) {
        return WATCHERS.entrySet().stream().anyMatch(entry -> watchesLevel(level, entry)
                && FieldNetwork.interested(entry.getKey(), FieldNetwork.RF));
    }

    private static boolean watchesLevel(ServerLevel level, Map.Entry<ServerPlayer, Map<Region, SentRf>> watcher) {
        return watcher.getKey().serverLevel().getServer() == level.getServer()
                && watcher.getValue().keySet().stream().anyMatch(region -> region.dimension().equals(level.dimension().location()));
    }

    public static void publishRf(ServerLevel level, List<RfFlow.Sample> samples) {
        if (WATCHERS.isEmpty()) return;
        var regions = new HashMap<Region, Map<RfFlow.Edge, RfFlow.Sample>>();
        var dimension = level.dimension().location();
        for (var observer : WATCHERS.entrySet()) {
            ServerPlayer player = observer.getKey();
            if (player.serverLevel().getServer() != level.getServer()) continue;
            var views = observer.getValue();
            boolean interested = FieldNetwork.interested(player, FieldNetwork.RF);
            int interestRevision = FieldNetwork.revision(player, FieldNetwork.RF);
            views.replaceAll((region, previous) -> {
                if (!region.dimension().equals(dimension)) return previous;
                var current = interested ? regions.computeIfAbsent(region, key -> select(key, samples))
                        : Map.<RfFlow.Edge, RfFlow.Sample>of();
                if (current.isEmpty() && previous.edges().isEmpty()) return SentRf.EMPTY;
                boolean initial = previous.revision() != interestRevision;
                var changed = current.values().stream()
                        .filter(sample -> initial || !sample.equals(previous.edges().get(sample.edge()))).toList();
                var removed = initial ? List.<RfFlow.Edge>of() : previous.edges().keySet().stream()
                        .filter(edge -> !current.containsKey(edge)).toList();
                if (initial || !changed.isEmpty() || !removed.isEmpty()) send(player, region, initial, changed, removed);
                return current.isEmpty() ? SentRf.EMPTY : new SentRf(interestRevision, current);
            });
        }
    }

    private static Map<RfFlow.Edge, RfFlow.Sample> select(Region region, List<RfFlow.Sample> samples) {
        var center = SectionPos.of(region.section()).center();
        var base = VoxelGrid.originAround(center.getX(), center.getY(), center.getZ());
        var selected = new LinkedHashMap<RfFlow.Edge, RfFlow.Sample>();
        samples.stream().filter(sample -> {
            var block = BlockPos.of(sample.edge().position());
            return VoxelGrid.BLOCKS.contains(block.getX() - base.x(), block.getY() - base.y(), block.getZ() - base.z());
        }).sorted(Comparator.<RfFlow.Sample>comparingDouble(sample -> BlockPos.of(sample.edge().position()).distSqr(center))
                .thenComparingLong(sample -> sample.edge().position())
                .thenComparingInt(sample -> sample.edge().axis()))
                .limit(RfNetwork.MAX_EDGES).forEach(sample -> selected.put(sample.edge(), sample));
        return selected;
    }

    private static void send(ServerPlayer player, Region region, boolean initial, List<RfFlow.Sample> changed,
                             List<RfFlow.Edge> removed) {
        var state = new RfState(region.dimension(), initial, changed, removed);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RfFrame(region.section(), state));
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) WATCHERS.remove(player);
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        WATCHERS.keySet().removeIf(player -> player.serverLevel().getServer() == event.getServer());
    }

    public record Region(ResourceLocation dimension, long section) {
        public static Region at(ResourceLocation dimension, BlockPos position) {
            return new Region(dimension, SectionPos.asLong(position));
        }
    }

    public record RfFrame(long section, RfState state) {
        void write(FriendlyByteBuf out) {
            out.writeLong(section);
            RfState.encode(state, out);
        }

        static RfFrame read(FriendlyByteBuf in) {
            return new RfFrame(in.readLong(), RfState.decode(in));
        }

        public Region region() {
            return new Region(state.dimension(), section);
        }
    }

    private record SentRf(int revision, Map<RfFlow.Edge, RfFlow.Sample> edges) {
        private static final SentRf EMPTY = new SentRf(-1, Map.of());
    }
}
