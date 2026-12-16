package art.arcane.auram.chronos;

import art.arcane.auram.Auram;
import art.arcane.auram.chronos.api.Operations;
import art.arcane.auram.chronos.api.Quiet;
import art.arcane.auram.chronos.api.PredictionLane;
import art.arcane.auram.chronos.api.DistanceOrder.Input;
import art.arcane.auram.chronos.api.DistanceOrder.Order;
import net.minecraftforge.event.TickEvent;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.DaylightDetectorBlockEntity;
import net.minecraft.world.item.crafting.Recipe;
import java.util.function.IntConsumer;
import com.google.gson.Gson;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class Chronos {
    public enum Site { FURNACE, SMOKER, DETECTOR, ITEMS, LIVING }
    public enum Mode { OFF, OBSERVE, SHADOW, APPLY }
    public record Span(int tick, long start, long end, String dimension, int chunkX, int chunkZ,
                       long position, int lifetime, int slot, Site site, Mode mode, int size,
                       String input, String output, String reason, Double distance, PredictionLane.Timing prediction) {}
    private static final class Subject {
        final int lifetime;
        final int[] slots = new int[Site.values().length];
        Subject(int lifetime) { this.lifetime = lifetime; }
    }
    private static final class Stats {
        long calls, nanos, units;
        final Map<String, Long> outcomes = new HashMap<>();
    }
    private static final ThreadLocal<Chronos> OWNER = new ThreadLocal<>();
    private final MinecraftServer server;
    private final PredictionLane lane;
    private final int workers;
    private final Map<Long, PredictionLane.Ticket<Input, Order>> pending = new HashMap<>();
    private final Operations catalog = new Operations();
    private final BlockBindings blocks = new BlockBindings(catalog);
    private Frame active;
    public static final class Frame {
        private final Frame previous;
        private final AbstractFurnaceBlockEntity machine;
        private final int burn, progress;
        private final Site site;
        private String reason;
        private Frame(Frame previous, AbstractFurnaceBlockEntity machine, int burn, int progress, Site site) {
            this.previous = previous;
            this.machine = machine;
            this.burn = burn;
            this.progress = progress;
            this.site = site;
            reason = burn == 0 && progress == 0 && machine.isEmpty() ? "idle-native-callback" : "native";
        }
        public String reason() { return reason; }
    }

    public Frame enter(AbstractFurnaceBlockEntity furnace, int burn, int progress, Site site) {
        return active = new Frame(active, furnace, burn, progress, site);
    }
    public void leave(Frame frame) { active = frame.previous; }
    public boolean advance(AbstractFurnaceBlockEntity machine, Recipe<?> recipe, int burn, int progress,
                           int duration, int nativeValue, IntConsumer store) {
        var frame = active;
        if (frame == null || frame.machine != machine || modes.get(frame.site) == Mode.OBSERVE) return false;
        if (frame.previous != null || frame.burn - 1 != burn || frame.progress != progress) {
            frame.reason = "interrupted";
            return false;
        }
        var operation = frame.site == Site.SMOKER ? blocks.smoker : blocks.furnace;
        var view = new BlockBindings.Cook(machine, recipe, new Quiet.Recipe(frame.burn, progress, duration, 1, 1, true), nativeValue, store);
        String rejection = operation.inspect(view);
        if (rejection != null) {
            frame.reason = rejection;
            return false;
        }
        var snapshot = operation.binding().capture(view);
        var delta = operation.compute(snapshot);
        if (delta.steps() == 0) {
            frame.reason = delta.stop().name();
            return false;
        }
        if (!operation.binding().valid(view, snapshot, delta)) {
            frame.reason = "mismatch";
            modes.put(frame.site, Mode.OFF);
            return false;
        }
        if (modes.get(frame.site) != Mode.APPLY) {
            frame.reason = "matched";
            return false;
        }
        frame.reason = "eager";
        operation.binding().apply(view, delta);
        return true;
    }

    public boolean sleep(DaylightDetectorBlockEntity detector, long time) {
        var view = new BlockBindings.Detector(detector, time);
        var entry = blocks.detector;
        return modes.get(Site.DETECTOR) == Mode.APPLY && entry.inspect(view) == null
                && entry.binding().valid(view, time, entry.compute(entry.binding().capture(view)));
    }
    private final Operations.Bound<SensorBinding.View, art.arcane.auram.chronos.api.DistanceOrder.Input,
            art.arcane.auram.chronos.api.DistanceOrder.Order> items = SensorBinding.register(catalog, true),
            living = SensorBinding.register(catalog, false);
    private final String session = UUID.randomUUID().toString();
    private final IdentityHashMap<Object, Subject> subjects = new IdentityHashMap<>();
    private final EnumMap<Site, Stats> stats = new EnumMap<>(Site.class);
    private final EnumMap<Site, Mode> modes = new EnumMap<>(Site.class);
    private final ArrayList<Span> spans = new ArrayList<>();
    private final int limit;
    private long dropped;
    private int lifetime;

    private Chronos(MinecraftServer server, Mode mode, int limit, PredictionLane.Limits limits) {
        this.server = server;
        this.lane = new PredictionLane(limits);
        workers = limits.workers();
        this.limit = Math.min(65536, Math.max(0, limit));
        for (Site site : Site.values()) {
            modes.put(site, mode);
            stats.put(site, new Stats());
        }
    }

    public static Chronos start(MinecraftServer server, Mode mode, int limit) {
        return start(server, mode, limit, PredictionLane.Limits.defaults(0));
    }

    public static Chronos start(MinecraftServer server, Mode mode, int limit, PredictionLane.Limits limits) {
        if (!server.isSameThread()) throw new IllegalStateException("Not server owner");
        var old = OWNER.get();
        if (old != null) old.lane.close();
        OWNER.remove();
        if (mode == Mode.OFF) return null;
        Chronos runtime = new Chronos(server, mode, limit, limits);
        OWNER.set(runtime);
        return runtime;
    }

    public static Chronos current(Level level, Site site) {
        Chronos runtime = OWNER.get();
        return runtime != null && runtime.modes.get(site) != Mode.OFF && level instanceof ServerLevel world
                && runtime.server == world.getServer() ? runtime : null;
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        var runtime = OWNER.get();
        if (runtime != null && runtime.server == event.getServer()) start(runtime.server, Mode.OFF, 0);
    }

    @SubscribeEvent
    public static void dispatch(TickEvent.ServerTickEvent event) {
        var runtime = OWNER.get();
        if (runtime == null || runtime.server != event.getServer() || event.phase != TickEvent.Phase.END) return;
        int now = runtime.server.getTickCount();
        runtime.pending.values().removeIf(job -> job.priority().deadline() < now);
        runtime.lane.expire(now);
        runtime.lane.dispatch();
    }

    public boolean recording() { return spans.size() < limit; }

    public void record(Level level, BlockPos pos, Object key, Site site, long start, long end,
                       int size, String input, String output, String reason) {
        record(level, pos, key, site, start, end, size, input, output, reason, null);
    }

    private void record(Level level, BlockPos pos, Object key, Site site, long start, long end,
                        int size, String input, String output, String reason, PredictionLane.Timing timing) {
        Stats totals = stats.get(site);
        totals.calls++;
        totals.outcomes.merge(reason, 1L, Long::sum);
        totals.units += size;
        totals.nanos += end - start;
        if (!recording()) {
            if (limit != 0) dropped++;
            return;
        }
        Subject subject = subjects.computeIfAbsent(key, ignored -> new Subject(++lifetime));
        double distance = distance(level, pos);
        spans.add(new Span(server.getTickCount(), start, end, level.dimension().location().toString(),
                pos.getX() >> 4, pos.getZ() >> 4, pos.asLong(), subject.lifetime, ++subject.slots[site.ordinal()],
                site, modes.get(site), size, input, output, reason, Double.isFinite(distance) ? distance : null, timing));
    }

    private static double distance(Level level, BlockPos pos) {
        double distance = Double.POSITIVE_INFINITY;
        for (var player : level.players()) distance = Math.min(distance, player.distanceToSqr(pos.getCenter()));
        return Math.sqrt(distance);
    }

    public void export(Path file) throws IOException {
        try (var writer = Files.newBufferedWriter(file)) {
            new Gson().toJson(Map.of("session", session, "dropped", dropped, "stats", stats, "spans", spans, "lane", lane.status()), writer);
        }
    }

    private static String order(List<? extends Entity> candidates) {
        long hash = 1;
        for (var candidate : candidates) hash = 31 * hash + candidate.getId();
        return Long.toHexString(hash);
    }

    public void sort(Site site, Villager observer, List<Entity> candidates,
                     Comparator<Entity> comparator, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> nativeSort) {
        String before = recording() ? order(candidates) : null;
        long start = System.nanoTime();
        var entry = site == Site.ITEMS ? items : living;
        String reason = "native";
        PredictionLane.Timing timing = null;
        if (modes.get(site) == Mode.APPLY && site == Site.ITEMS && catalog.active(entry)) {
            var view = new SensorBinding.View(observer, candidates, comparator);
            var outcome = predict(view);
            reason = outcome.reason;
            timing = outcome.timing;
            if (!outcome.applied) nativeSort.call(candidates, comparator);
        } else if (modes.get(site) == Mode.SHADOW && catalog.active(entry) && candidates.size() <= 2048) {
            var view = new SensorBinding.View(observer, candidates, comparator);
            reason = entry.inspect(view);
            if (reason == null) {
                var input = entry.binding().capture(view);
                var proposed = entry.compute(input);
                var copy = new ArrayList<>(candidates);
                nativeSort.call(candidates, comparator);
                reason = "matched";
                for (int rank = 0; rank < candidates.size(); rank++) {
                    if (candidates.get(rank) != copy.get(proposed.index(rank))) {
                        reason = "mismatch";
                        modes.put(site, Mode.OFF);
                        break;
                    }
                }
            } else nativeSort.call(candidates, comparator);
        } else nativeSort.call(candidates, comparator);
        long end = System.nanoTime();
        record(observer.level(), observer.blockPosition(), observer, site, start, end, candidates.size(),
                before, recording() ? order(candidates) : null, reason, timing);
    }

    private record Outcome(boolean applied, String reason, PredictionLane.Timing timing) {}

    private Outcome predict(SensorBinding.View view) {
        var observer = view.observer();
        long key = SensorBinding.id(observer);
        int tick = server.getTickCount(), count = view.candidates().size();
        var previous = pending.remove(key);
        String rejection = count < 32 ? "small" : count > 2048 ? "large" : items.inspect(view);
        if (rejection != null) {
            if (previous != null) lane.retire(key, previous);
            return new Outcome(false, rejection, null);
        }
        var pos = observer.blockPosition();
        var area = new PredictionLane.Area(observer.level().dimension().location().toString(), pos.getX() >> 4, pos.getZ() >> 4);
        var priority = new PredictionLane.Priority(area, tick + 20, 0, distance(observer.level(), pos));
        int bytes = 1024 + count * 96;
        var binding = items.binding();
        var kernel = items.family().behavior();
        if (workers == 0) {
            var current = lane.offer(key, tick, priority, bytes, kernel, () -> binding.capture(view));
            if (current == null) return new Outcome(false, "budget", null);
            try {
                var answer = current.ready();
                if (answer.failure() != null) return new Outcome(false, answer.failure(), null);
                if (!binding.valid(view, current.input(), answer.value())) return new Outcome(false, "stale", null);
                binding.apply(view, answer.value());
                return new Outcome(true, "sync", null);
            } finally { lane.retire(key, current); }
        }
        var answer = previous == null ? null : previous.ready();
        String reason = previous == null ? "cold" : previous.priority().deadline() != tick ? "unexpected-slot"
                : !area.equals(previous.priority().area()) ? "moved" : answer == null ? "late"
                : answer.failure() != null ? answer.failure()
                : !binding.valid(view, previous.input(), answer.value()) ? "stale" : "accepted";
        boolean accepted = reason.equals("accepted");
        if (previous != null) lane.retire(key, previous);
        var next = lane.offer(key, tick, priority, bytes, kernel, () -> accepted ? previous.input() : binding.capture(view));
        if (next != null) pending.put(key, next);
        else if (previous == null) reason = "budget";
        if (accepted) binding.apply(view, answer.value());
        return new Outcome(accepted, reason, answer == null ? null : answer.timing());
    }
}
