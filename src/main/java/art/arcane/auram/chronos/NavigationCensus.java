package art.arcane.auram.chronos;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.Path;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class NavigationCensus {
    private static final ThreadLocal<Request> ACTIVE = new ThreadLocal<>();
    private final Chronos runtime;
    private final Map<String, Long> counts = new HashMap<>();
    private final Map<Cell, Seen> recent = new LinkedHashMap<>();
    private long sequence;

    private record Cell(String dimension, long position) {}
    private record Seen(long request, long subject, int tick) {}

    NavigationCensus(Chronos runtime) { this.runtime = runtime; }

    public static Request active() { return ACTIVE.get(); }

    private void count(String key, long amount) {
        counts.merge(counts.size() < 256 || counts.containsKey(key) ? key : "other", amount, Long::sum);
    }

    Map<String, Object> snapshot() { return Map.of("counts", Map.copyOf(counts), "cells", recent.size()); }

    void edit(Level level, BlockPos pos) {
        if (recent.isEmpty()) return;
        String dimension = level.dimension().location().toString();
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
            if (recent.remove(new Cell(dimension, BlockPos.asLong(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz))) != null)
                count("edited", 1);
        }
    }

    public Request enter(Mob mob) {
        Request request = new Request(mob);
        ACTIVE.set(request);
        return request;
    }

    public final class Request implements AutoCloseable {
        private final Request previous = active();
        private final Mob mob;
        private final String dimension;
        private final long subject, id = ++sequence;
        private final int tick;
        private final long start;
        private final String caller;
        private String evaluator = "none";
        private int searches, visits, expansions, types, floors, hazards;
        private boolean cancelled;
        private long searchTime, neighbors, classification, floor, hazard, typeStart, floorStart, hazardStart;

        private Request(Mob mob) {
            this.mob = mob;
            dimension = mob.level().dimension().location().toString();
            tick = mob.getServer().getTickCount();
            subject = ((Lifetime) mob).auram$chronosLifetime();
            caller = StackWalker.getInstance().walk(frames -> frames.limit(32).map(StackWalker.StackFrame::getClassName)
                    .filter(name -> name.startsWith("net.minecraft.world.entity.ai.behavior.")
                            || name.startsWith("net.minecraft.world.entity.ai.goal."))
                    .findFirst().orElse("other"));
            start = System.nanoTime();
        }

        public void search(NodeEvaluator nodes, long nanos) {
            evaluator = nodes.getClass().getName();
            searches++;
            searchTime += nanos;
        }

        public void visit() { visits++; }
        public void cancel(Mob source) { if (source == mob) cancelled = true; }
        public void neighbors(long nanos) { expansions++; neighbors += nanos; }
        public void beginType() { typeStart = System.nanoTime(); }
        public void endType() { types++; classification += System.nanoTime() - typeStart; }
        public void beginFloor() { floorStart = System.nanoTime(); }
        public void endFloor() { floors++; floor += System.nanoTime() - floorStart; }
        public void beginHazard(BlockPos pos) {
            Cell cell = new Cell(dimension, pos.asLong());
            Seen prior = recent.put(cell, new Seen(id, subject, tick));
            if (recent.size() > 16384) recent.remove(recent.keySet().iterator().next());
            if (prior != null && prior.request != id) {
                int age = tick - prior.tick;
                count(age == 0 ? "sameTick" : age <= 5 ? "1-5" : age <= 40 ? "6-40" : "older", 1);
                if (prior.subject != subject) count("otherMob", 1);
            }
            hazardStart = System.nanoTime();
        }
        public void endHazard() { hazards++; hazard += System.nanoTime() - hazardStart; }

        public void finish(Path result, Path before) {
            long end = System.nanoTime();
            String reason = searches == 0 ? result == null ? cancelled ? "cancelled" : "withheld" : result == before ? "reuse" : "external"
                    : result == null ? "none" : result.canReach() ? "reached" : "partial";
            String signature = caller + ":" + mob.getClass().getName() + ":" + evaluator;
            count(signature, 1);
            count("searches", searches); count("searchNanos", searchTime); count("visits", visits);
            count("expansions", expansions); count("neighborNanos", neighbors);
            count("types", types); count("typeNanos", classification);
            count("floors", floors); count("floorNanos", floor);
            count("hazards", hazards); count("hazardNanos", hazard);
            runtime.record(mob.level(), mob.blockPosition(), mob, Chronos.Site.GROUND, start, end, visits,
                    signature, "searches=" + searches + ",hazards=" + hazards + ",neighbors=" + neighbors, reason);
        }

        @Override public void close() {
            if (previous == null) ACTIVE.remove(); else ACTIVE.set(previous);
        }
    }
}
