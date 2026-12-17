package art.arcane.auram.chronos;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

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

    public static Request profiling() {
        var request = active();
        return request != null && request.profile ? request : null;
    }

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

    public Request enter(Mob mob, Object navigation) {
        Request request = new Request(mob, navigation);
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
        private final boolean profile = runtime.groundMode() == Chronos.Mode.OBSERVE;
        private final boolean nativeNavigation;
        private PathNavigationRegion terrain;
        private GroundEngine.Search search;
        private int depth, slot;
        private boolean evaluating;
        private String evaluator = "none";
        private int searches, visits, expansions, types, floors, hazards;
        private boolean cancelled;
        private long searchTime, neighbors, classification, floor, hazard, typeStart, floorStart, hazardStart;

        private Request(Mob mob, Object navigation) {
            this.mob = mob;
            nativeNavigation = previous == null && mob.getClass() == Villager.class && mob.getNavigation() == navigation;
            dimension = mob.level().dimension().location().toString();
            tick = mob.getServer().getTickCount();
            subject = ((Lifetime) mob).auram$chronosLifetime();
            caller = !profile && !runtime.recording() ? "unattributed" : StackWalker.getInstance().walk(frames -> frames.limit(32).map(StackWalker.StackFrame::getClassName)
                    .filter(name -> name.startsWith("net.minecraft.world.entity.ai.behavior.")
                            || name.startsWith("net.minecraft.world.entity.ai.goal."))
                    .findFirst().orElse("other"));
            start = System.nanoTime();
        }

        public void beginSearch(NodeEvaluator nodes, PathNavigationRegion region, Mob source) {
            if (++depth == 1 && source == mob && nativeNavigation && nodes.getClass() == WalkNodeEvaluator.class && !profile) {
                terrain = region;
                search = new GroundEngine.Search(id, subject, caller, tick);
            }
        }

        public BlockPathTypes hazard(BlockGetter region, BlockPos.MutableBlockPos cursor, BlockPathTypes initial,
                                     Operation<BlockPathTypes> original) {
            if (profile) {
                beginHazard(cursor);
                try { return original.call(region, cursor, initial); }
                finally { endHazard(); }
            }
            hazards++;
            if (depth != 1 || evaluating || terrain == null || terrain != region || initial != BlockPathTypes.WALKABLE
                    || Chronos.current(mob.level(), Chronos.Site.GROUND) != runtime) return original.call(region, cursor, initial);
            evaluating = true;
            try { return runtime.ground().evaluate(search, ++slot, mob, terrain, cursor, original); }
            finally { evaluating = false; }
        }

        public void search(NodeEvaluator nodes, long nanos) {
            if (--depth == 0) terrain = null;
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
            if (profile) {
                count("types", types); count("typeNanos", classification);
                count("floors", floors); count("floorNanos", floor);
                count("hazardNanos", hazard);
            }
            count("hazards", hazards);
            String output = runtime.recording() ? "request=" + id + ",searches=" + searches + ",hazards=" + hazards + ",neighbors=" + neighbors : "";
            runtime.record(mob.level(), mob.blockPosition(), mob, Chronos.Site.GROUND, start, end, visits, signature, output, reason);
        }

        @Override public void close() {
            if (previous == null) ACTIVE.remove(); else ACTIVE.set(previous);
        }
    }
}
