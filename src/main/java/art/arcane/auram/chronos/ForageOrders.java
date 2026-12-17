package art.arcane.auram.chronos;

import art.arcane.auram.chronos.api.Operations;
import art.arcane.auram.chronos.api.PredictionLane;
import net.minecraft.world.entity.npc.Villager;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

import static art.arcane.auram.chronos.api.DistanceOrder.*;
import static art.arcane.auram.chronos.api.PredictionLane.*;

final class ForageOrders {
    private static final int PERIOD = 20, MAX_OBSERVERS = 96, MAX_POINTS = 131072;
    private final Map<Long, Scan> scans = new HashMap<>();
    private final PredictionLane lane;
    private final Operations.Bound<SensorBinding.View, Input, Order> items;
    private final boolean async;
    private int points;
    private long prepared, captureNanos, dispatchNanos, validationNanos, inlineNanos, installNanos;

    record Result(boolean applied, String reason, Timing timing) {}

    private static final class Scan {
        final WeakReference<Villager> owner;
        final String dimension;
        final Input input;
        final Order order;
        final int due;
        Ticket<Input, Order> job;
        boolean declined;

        Scan(Villager observer, Input input, Order order, int due) {
            owner = new WeakReference<>(observer);
            dimension = observer.level().dimension().location().toString();
            this.input = input;
            this.order = order;
            this.due = due;
        }
    }

    ForageOrders(PredictionLane lane, Operations.Bound<SensorBinding.View, Input, Order> items, boolean async) {
        this.lane = lane;
        this.items = items;
        this.async = async;
    }

    private static Area area(Villager observer) {
        var pos = observer.blockPosition();
        return new Area(observer.level().dimension().location().toString(), pos.getX() >> 4, pos.getZ() >> 4);
    }

    void prepare(int now) {
        if (scans.isEmpty()) return;
        long start = System.nanoTime();
        var iterator = scans.values().iterator();
        while (iterator.hasNext()) {
            Scan scan = iterator.next();
            if (scan.due <= now) {
                release(scan);
                iterator.remove();
            } else if (async && scan.due == now + 1 && scan.job == null) {
                Villager observer = scan.owner.get();
                if (observer == null || observer.isRemoved() || !scan.dimension.equals(observer.level().dimension().location().toString())) continue;
                Point point = SensorBinding.point(observer);
                if (point.equals(scan.input.observer())) continue;
                Priority priority = new Priority(area(observer), scan.due, 0, Chronos.distance(observer.level(), observer.blockPosition()));
                scan.job = lane.offer(point.lifetime(), now, priority, 1024 + scan.input.candidates().size() * 96,
                        items.family().behavior(), () -> new Input(point, scan.input.candidates()));
                scan.declined = scan.job == null;
                if (!scan.declined) prepared++;
            }
        }
        dispatchNanos += System.nanoTime() - start;
    }

    private void release(Scan scan) {
        if (scan.job != null) lane.retire(scan.input.observer().lifetime(), scan.job);
        points -= scan.input.candidates().size();
    }

    void clear() {
        scans.values().forEach(this::release);
        scans.clear();
    }

    static String miss(Ticket<Input, Order> job, Answer<Order> answer, int tick, Area area, Point observer, boolean same) {
        if (job.deadline() != tick) return "unexpected-slot";
        if (!area.equals(job.priority().area()) || !observer.equals(job.input().observer())) return "moved";
        if (!same) return "stale";
        if (answer == null) return "late";
        return answer.failure();
    }

    Result sort(SensorBinding.View view, int tick, boolean shadow,
                com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> nativeSort) {
        int count = view.candidates().size();
        Villager observer = view.observer();
        long key = SensorBinding.id(observer);
        Scan previous = scans.remove(key);
        try {
            String rejection = count < 256 ? "small" : count > 2048 ? "large" : items.inspect(view);
            if (rejection != null) return new Result(false, rejection, null);
            long start = System.nanoTime();
            Point point = SensorBinding.point(observer);
            boolean same = previous != null && previous.owner.get() == observer && previous.due == tick
                    && previous.dimension.equals(observer.level().dimension().location().toString())
                    && SensorBinding.sameCandidates(view, previous.input);
            Input input = same ? new Input(point, previous.input.candidates()) : items.binding().capture(view);
            captureNanos += System.nanoTime() - start;
            String reason = previous == null ? "cold" : previous.due != tick ? "unexpected-slot"
                    : !same ? "stale" : previous.declined ? "budget" : "sync";
            Order order = null;
            Timing timing = null;
            if (same && point.equals(previous.input.observer())) {
                order = previous.order;
                reason = "cached";
            } else if (previous != null && previous.job != null) {
                var answer = previous.job.ready();
                reason = miss(previous.job, answer, tick, area(observer), point, same);
                if (reason == null) {
                    order = answer.value();
                    timing = answer.timing();
                    reason = "accepted";
                }
            }
            if (order == null) {
                start = System.nanoTime();
                order = items.compute(input);
                inlineNanos += System.nanoTime() - start;
            }
            start = System.nanoTime();
            boolean valid = SensorBinding.ordered(view, order);
            validationNanos += System.nanoTime() - start;
            if (!valid) return new Result(false, "comparator", null);
            start = System.nanoTime();
            if (shadow) {
                var copy = new ArrayList<>(view.candidates());
                nativeSort.call(view.candidates(), view.comparator());
                for (int rank = 0; rank < count; rank++) {
                    if (view.candidates().get(rank) != copy.get(order.index(rank))) return new Result(true, "mismatch", timing);
                }
                reason = timing == null ? "matched" : "worker-matched";
            } else {
                items.binding().apply(view, order);
                if (timing != null) lane.consume(key, previous.job);
            }
            installNanos += System.nanoTime() - start;
            int retained = points - (previous == null ? 0 : previous.input.candidates().size());
            if (scans.size() < MAX_OBSERVERS && retained + count <= MAX_POINTS) {
                scans.put(key, new Scan(observer, input, order, tick + PERIOD));
                points += count;
            }
            return new Result(true, reason, timing);
        } finally {
            if (previous != null) release(previous);
        }
    }

    Map<String, Object> snapshot() {
        return Map.of("observers", scans.size(), "points", points, "prepared", prepared, "captureNanos", captureNanos,
                "dispatchNanos", dispatchNanos, "validationNanos", validationNanos, "inlineNanos", inlineNanos, "installNanos", installNanos);
    }
}
