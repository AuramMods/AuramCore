package art.arcane.auram.chronos;

import art.arcane.auram.Auram;
import art.arcane.auram.chronos.api.Operations;
import art.arcane.auram.chronos.api.Quiet;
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
import java.util.List;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class Chronos {
    public enum Site { FURNACE, SMOKER, DETECTOR, ITEMS, LIVING }
    public enum Mode { OFF, OBSERVE, SHADOW, APPLY }
    public record Span(int tick, long start, long end, String dimension, int chunkX, int chunkZ,
                       long position, int lifetime, int slot, Site site, Mode mode, int size,
                       String input, String output, String reason, Double distance) {}
    private static final class Subject {
        final int lifetime;
        final int[] slots = new int[Site.values().length];
        Subject(int lifetime) { this.lifetime = lifetime; }
    }
    private static final class Stats {
        long calls, nanos, units;
    }
    private static final ThreadLocal<Chronos> OWNER = new ThreadLocal<>();
    private final MinecraftServer server;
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

    private Chronos(MinecraftServer server, Mode mode, int limit) {
        this.server = server;
        this.limit = Math.min(65536, Math.max(0, limit));
        for (Site site : Site.values()) {
            modes.put(site, mode);
            stats.put(site, new Stats());
        }
    }

    public static Chronos start(MinecraftServer server, Mode mode, int limit) {
        if (!server.isSameThread()) throw new IllegalStateException("Not server owner");
        OWNER.remove();
        if (mode == Mode.OFF) return null;
        Chronos runtime = new Chronos(server, mode, limit);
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
        OWNER.remove();
    }

    public boolean recording() { return spans.size() < limit; }

    public void record(Level level, BlockPos pos, Object key, Site site, long start, long end,
                       int size, String input, String output, String reason) {
        Stats totals = stats.get(site);
        totals.calls++;
        totals.units += size;
        totals.nanos += end - start;
        if (!recording()) {
            if (limit != 0) dropped++;
            return;
        }
        Subject subject = subjects.computeIfAbsent(key, ignored -> new Subject(++lifetime));
        double distance = Double.POSITIVE_INFINITY;
        for (var player : level.players()) distance = Math.min(distance, player.distanceToSqr(pos.getCenter()));
        spans.add(new Span(server.getTickCount(), start, end, level.dimension().location().toString(),
                pos.getX() >> 4, pos.getZ() >> 4, pos.asLong(), subject.lifetime, ++subject.slots[site.ordinal()],
                site, modes.get(site), size, input, output, reason, Double.isFinite(distance) ? Math.sqrt(distance) : null));
    }

    public void export(Path file) throws IOException {
        try (var writer = Files.newBufferedWriter(file)) {
            new Gson().toJson(java.util.Map.of("session", session, "dropped", dropped, "stats", stats, "spans", spans), writer);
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
        if (modes.get(site) == Mode.SHADOW && catalog.active(entry) && candidates.size() <= 2048) {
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
                before, recording() ? order(candidates) : null, reason);
    }
}
