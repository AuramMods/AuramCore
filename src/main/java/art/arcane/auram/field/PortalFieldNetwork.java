package art.arcane.auram.field;

import art.arcane.auram.Auram;
import art.arcane.auram.rf.RfFlow;
import art.arcane.auram.rf.RfNetwork;
import art.arcane.auram.rf.RfState;
import art.arcane.auram.vapor.VaporNetwork;
import art.arcane.auram.vapor.VaporState;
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
    private static final Map<ServerPlayer, Map<Region, Watch>> WATCHERS = new IdentityHashMap<>();
    private static Consumer<RfFrame> rfReceiver = frame -> {};
    private static Consumer<VaporFrame> vaporReceiver = frame -> {};

    private PortalFieldNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(RfFrame.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RfFrame::write)
                .decoder(RfFrame::read)
                .consumerMainThread((frame, context) -> rfReceiver.accept(frame))
                .add();
        CHANNEL.messageBuilder(VaporFrame.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(VaporFrame::write)
                .decoder(VaporFrame::read)
                .consumerMainThread((frame, context) -> vaporReceiver.accept(frame))
                .add();
    }

    public static void setRfReceiver(Consumer<RfFrame> listener) {
        rfReceiver = listener;
    }

    public static void setVaporReceiver(Consumer<VaporFrame> listener) {
        vaporReceiver = listener;
    }

    public static void setPortalViews(ServerPlayer player, Map<ResourceLocation, Set<BlockPos>> destinations) {
        Map<Region, Watch> previous = WATCHERS.getOrDefault(player, Map.of());
        var current = new LinkedHashMap<Region, Watch>();
        if (!destinations.isEmpty() && CHANNEL.isRemotePresent(player.connection.connection)) {
            destinations.forEach((dimension, positions) -> {
                for (BlockPos position : positions) {
                    if (current.size() >= MAX_REGIONS) break;
                    var region = Region.at(dimension, position);
                    current.computeIfAbsent(region, key -> previous.getOrDefault(key, new Watch()));
                }
            });
        }
        for (var entry : previous.entrySet()) {
            var region = entry.getKey();
            if (current.containsKey(region)) continue;
            var watch = entry.getValue();
            if (!watch.rf.edges().isEmpty()) sendRf(player, region, true, List.of(), List.of());
            if (!watch.vapor.sources().isEmpty()) sendVapor(player, region, true, List.of(), List.of(), List.of());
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

    public static boolean needsVaporSources(ServerLevel level) {
        return WATCHERS.entrySet().stream().anyMatch(entry -> watchesLevel(level, entry)
                && FieldNetwork.interested(entry.getKey(), FieldNetwork.VAPOR));
    }

    private static boolean watchesLevel(ServerLevel level, Map.Entry<ServerPlayer, Map<Region, Watch>> watcher) {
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
            views.forEach((region, watch) -> {
                if (!region.dimension().equals(dimension)) return;
                var previous = watch.rf;
                var current = interested ? regions.computeIfAbsent(region, key -> select(key, samples))
                        : Map.<RfFlow.Edge, RfFlow.Sample>of();
                if (current.isEmpty() && previous.edges().isEmpty()) return;
                boolean initial = previous.revision() != interestRevision;
                var changed = current.values().stream()
                        .filter(sample -> initial || !sample.equals(previous.edges().get(sample.edge()))).toList();
                var removed = initial ? List.<RfFlow.Edge>of() : previous.edges().keySet().stream()
                        .filter(edge -> !current.containsKey(edge)).toList();
                if (initial || !changed.isEmpty() || !removed.isEmpty()) sendRf(player, region, initial, changed, removed);
                watch.rf = current.isEmpty() ? SentRf.EMPTY : new SentRf(interestRevision, current);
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

    private static void sendRf(ServerPlayer player, Region region, boolean initial, List<RfFlow.Sample> changed,
                             List<RfFlow.Edge> removed) {
        var state = new RfState(region.dimension(), initial, changed, removed);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RfFrame(region.section(), state));
    }

    public static void publishVapor(ServerLevel level, List<VaporState.Source> sources, List<VaporNetwork.Pulse> pulses) {
        if (WATCHERS.isEmpty()) return;
        var regions = new HashMap<Region, VaporSelection>();
        var dimension = level.dimension().location();
        for (var observer : WATCHERS.entrySet()) {
            var player = observer.getKey();
            if (player.serverLevel().getServer() != level.getServer()) continue;
            boolean interested = FieldNetwork.interested(player, FieldNetwork.VAPOR);
            int revision = FieldNetwork.revision(player, FieldNetwork.VAPOR);
            observer.getValue().forEach((region, watch) -> {
                if (!region.dimension().equals(dimension)) return;
                var previous = watch.vapor;
                var current = interested ? regions.computeIfAbsent(region, key -> selectVapor(key, sources, pulses))
                        : VaporSelection.EMPTY;
                if (current.sources().isEmpty() && current.pulses().isEmpty() && previous.sources().isEmpty()) return;
                boolean initial = previous.revision() != revision;
                var changed = current.sources().values().stream()
                        .filter(source -> initial || !source.equals(previous.sources().get(source.key()))).toList();
                var removed = initial ? List.<ClientFieldSources.Key>of() : previous.sources().keySet().stream()
                        .filter(key -> !current.sources().containsKey(key)).toList();
                if (initial || !changed.isEmpty() || !removed.isEmpty() || !current.pulses().isEmpty()) {
                    sendVapor(player, region, initial, changed, removed, current.pulses());
                }
                watch.vapor = current.sources().isEmpty() ? SentVapor.EMPTY : new SentVapor(revision, current.sources());
            });
        }
    }

    private static VaporSelection selectVapor(Region region, List<VaporState.Source> sources, List<VaporNetwork.Pulse> pulses) {
        var center = SectionPos.of(region.section()).center();
        var selected = new LinkedHashMap<ClientFieldSources.Key, VaporState.Source>();
        sources.stream().filter(source -> nearVapor(center, source.emitter().position(), 0))
                .sorted(Comparator.<VaporState.Source>comparingDouble(source -> source.emitter().position().distSqr(center))
                        .thenComparing(source -> source.key().provider()).thenComparing(source -> source.key().anchor()))
                .limit(VaporNetwork.MAX_EMITTERS_PER_CLIENT).forEach(source -> selected.put(source.key(), source));
        var selectedPulses = pulses.stream().filter(pulse -> nearVapor(center, pulse.position(), pulse.radius()))
                .limit(VaporNetwork.MAX_PULSES_PER_TICK).toList();
        return new VaporSelection(selected, selectedPulses);
    }

    private static boolean nearVapor(BlockPos center, BlockPos position, int radius) {
        int range = VoxelGrid.VAPOR_RADIUS + radius;
        return Math.abs(position.getX() - center.getX()) <= range && Math.abs(position.getY() - center.getY()) <= range
                && Math.abs(position.getZ() - center.getZ()) <= range;
    }

    private static void sendVapor(ServerPlayer player, Region region, boolean initial, List<VaporState.Source> changed,
                                  List<ClientFieldSources.Key> removed, List<VaporNetwork.Pulse> pulses) {
        var state = new VaporState(region.dimension(), initial, changed, removed, pulses);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new VaporFrame(region.section(), state));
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

    public record VaporFrame(long section, VaporState state) {
        void write(FriendlyByteBuf out) {
            out.writeLong(section);
            VaporState.encode(state, out);
        }

        static VaporFrame read(FriendlyByteBuf in) {
            return new VaporFrame(in.readLong(), VaporState.decode(in));
        }

        public Region region() {
            return new Region(state.dimension(), section);
        }
    }

    private static final class Watch {
        private SentRf rf = SentRf.EMPTY;
        private SentVapor vapor = SentVapor.EMPTY;
    }

    private record VaporSelection(Map<ClientFieldSources.Key, VaporState.Source> sources, List<VaporNetwork.Pulse> pulses) {
        private static final VaporSelection EMPTY = new VaporSelection(Map.of(), List.of());
    }

    private record SentVapor(int revision, Map<ClientFieldSources.Key, VaporState.Source> sources) {
        private static final SentVapor EMPTY = new SentVapor(-1, Map.of());
    }

    private record SentRf(int revision, Map<RfFlow.Edge, RfFlow.Sample> edges) {
        private static final SentRf EMPTY = new SentRf(-1, Map.of());
    }
}
