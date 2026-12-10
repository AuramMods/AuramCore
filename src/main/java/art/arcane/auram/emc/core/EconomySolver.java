package art.arcane.auram.emc.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds the largest valuation where no conversion produces more value than it consumes.
 *
 * <ol>
 *     <li>Hints are upper bounds on how an item is gathered. Each node's value is the cheapest of its
 *     hint and every conversion that produces it (worklist Bellman-Ford over the hypergraph).</li>
 *     <li>Multi-output conversions credit the other outputs at their current value and charge the rest
 *     to the output being priced. Outputs nothing else prices split the remainder.</li>
 *     <li>A repair pass then enforces {@code Σ outputs ≤ Σ inputs} on every conversion by lowering
 *     outputs, so multi-output allocation can never leave a profitable conversion.</li>
 *     <li>Cycles that keep lowering values are pack dupes. The most profitable conversion in such a
 *     cycle is excluded and reported, and the solve restarts.</li>
 * </ol>
 */
public final class EconomySolver {
    private static final double EPS = 1e-9;
    private static final boolean TRACE = Boolean.getBoolean("auram.emc.trace");
    /** Smallest relative drop that counts as a new value; smaller drops are rounding noise far below 1/precision. */
    static final double SETTLE = 1e-6;
    private static final int UPDATE_LIMIT = 40;
    /** A cycle is only cut for a conversion gaining at least this much; smaller gains are values still settling. */
    private static final double DUPE_GAIN = 1.001;
    /** Runaways without a gaining loop tolerated in a row before the most profitable cycle member is cut anyway. */
    private static final int QUIET_LIMIT = 20000;
    /** Loops cut before an attempt gives up its tainted values and restarts. */
    private static final int CUTS_PER_ATTEMPT = 50;
    private int quietRunaways;
    /**
     * Gain above which repair lowers outputs: the fixpoint only accepts improvements beyond {@link #SETTLE}, so loops
     * within that are settled routes, not value (the audit uses the same tolerance). A tighter repair threshold
     * ratchets such loops down step by step and drags everything downstream with them.
     */
    static final double REPAIR_GAIN = 1 + 2 * SETTLE;
    /** When set, a multi-output conversion only lowers outputs this array says it priced (the model's routes). */
    public int[] leftoverVia;
    /** Least gain a traced loop needs before one of its conversions is cut. */
    private double cycleGain = DUPE_GAIN;
    /** A conversion whose outputs must drop below this fraction to stop gaining makes value from nothing. */
    private static final double FREE = 0.1;
    /** An output priced from what is left after crediting byproducts must carry at least this share of the cost. */
    private static final double MIN_SHARE = 0.1;

    private final EconomyGraph graph;
    private final int nodes;
    private final List<Conversion> conversions;
    private final int[][] in;
    private final double[][] inAmt;
    private final int[][] out;
    private final double[][] outAmt;
    private final int[][] consumers;
    private final Conversion.Kind[] kinds;

    public final Set<String> excluded = new HashSet<>();
    public final List<String> dupeReports = new ArrayList<>();
    /** Nodes loot may not price because a gathering or crafting route already does (set between solve phases). */
    public boolean[] lootBlocked;
    /**
     * When positive, item values are floored to this grid as they are derived (the publisher's integer pass): each
     * output is floored from already-floored inputs, so rounding never makes a recipe gain. Values under one step
     * stay exact; the publisher leaves them unpriced.
     */
    public double quantum;
    /** Skip loot conversions entirely (the integer pass takes loot-priced values as given). */
    public boolean noLoot;
    /**
     * With {@link #lootBlocked}: a conversion with any input outside phase 1 may not lower a phase-1 node. The model's
     * phase 2 freezes phase-1 values; the publisher's integer pass re-derives everything and needs the same rule.
     */
    public boolean guardPhase;
    /** Diagnostics: -Dauram.emc.watchLower=node,node logs the conversion that first takes each node 10% under its start. */
    private static final Set<String> WATCH_LOWER = new HashSet<>(Arrays.asList(System.getProperty("auram.emc.watchLower", "").split(",")).stream().filter(x -> !x.isBlank()).toList());
    /** Conversions deferred to phase 2 (generators, guessed kills, chests): late however phase-1 their inputs are. */
    public boolean[] deferred;
    /**
     * Nodes the fixpoint may not price: the model withdrew them as contradicted guesses. The integer pass re-derives
     * every unbounded node, and would otherwise price them again from their cheap sources and carry the guess on.
     */
    public boolean[] unpriceable;
    /**
     * Publishing solves (integer pass, shadow prices) run on the exclusions the pricing solve settled: a node that
     * keeps falling is left where it is instead of cutting a recipe, and the publisher's own repair judges it.
     */
    public boolean frozen;
    private boolean[] stuck;

    private boolean[] itemNode;

    private double quantize(int node, double value) {
        if (quantum <= 0 || !itemNode[node]) return value;
        double q = Math.floor(value / quantum + 1e-9) * quantum;
        return q > 0 ? q : value;
    }

    public EconomySolver(EconomyGraph graph) {
        this.graph = graph;
        this.nodes = graph.size();
        this.conversions = graph.conversions();
        itemNode = new boolean[nodes];
        for (int i = 0; i < nodes; i++) itemNode[i] = EconomyGraph.isItem(graph.name(i));
        int n = conversions.size();
        in = new int[n][];
        inAmt = new double[n][];
        out = new int[n][];
        outAmt = new double[n][];
        List<List<Integer>> cons = new ArrayList<>(nodes);
        for (int i = 0; i < nodes; i++) cons.add(new ArrayList<>());
        for (int c = 0; c < n; c++) {
            Conversion conv = conversions.get(c);
            in[c] = new int[conv.inputs().size()];
            inAmt[c] = new double[in[c].length];
            for (int k = 0; k < in[c].length; k++) {
                in[c][k] = graph.find(conv.inputs().get(k).node());
                inAmt[c][k] = conv.inputs().get(k).amount();
                cons.get(in[c][k]).add(c);
            }
            out[c] = new int[conv.outputs().size()];
            outAmt[c] = new double[out[c].length];
            for (int k = 0; k < out[c].length; k++) {
                out[c][k] = graph.find(conv.outputs().get(k).node());
                outAmt[c][k] = conv.outputs().get(k).amount();
            }
        }
        kinds = new Conversion.Kind[n];
        for (int c = 0; c < n; c++) kinds[c] = conversions.get(c).kind();
        consumers = new int[nodes][];
        for (int i = 0; i < nodes; i++) consumers[i] = cons.get(i).stream().mapToInt(Integer::intValue).toArray();
    }

    public int conversionIndex(String id) {
        for (int c = 0; c < conversions.size(); c++) if (conversions.get(c).id().equals(id)) return c;
        return -1;
    }

    public static final class Result {
        public final double[] value;
        /** conversion index that set each node's value, or -1 for a hint */
        public final int[] via;

        Result(double[] value, int[] via) {
            this.value = value;
            this.via = via;
        }
    }

    /**
     * @param hints upper bounds (gathering values) by node name
     * @param pins  fixed values that are never lowered
     */
    public Result solve(Map<String, Double> hints, Map<String, Double> pins) {
        for (int attempt = 0; attempt < 500; attempt++) {
            long t = System.nanoTime();
            int before = excluded.size();
            Result r = attempt(hints, pins);
            attempts = attempt + 1;
            if (TRACE) System.err.printf("emc attempt %d: %d ms, %d new exclusions%s%n", attempt, (System.nanoTime() - t) / 1_000_000,
                    excluded.size() - before, r != null ? " (done)" : "");
            if (r != null) return r;
        }
        throw new IllegalStateException("EMC solver could not break all dupe cycles; last attempts: "
                + attemptLog.subList(Math.max(0, attemptLog.size() - 8), attemptLog.size()));
    }

    /** Attempts the last solve needed (each failed attempt excluded at least one dupe conversion). */
    public int attempts;

    private int limit() {
        return UPDATE_LIMIT;
    }

    /** Per-conversion copy of {@link #excluded}, refreshed at the start of each attempt (string lookups are hot). */
    private boolean[] active;

    /** Re-reads {@link #excluded} and {@link #only} into the per-conversion flags. */
    public void resetActive() {
        refreshActive();
    }

    private void refreshActive() {
        if (active == null) active = new boolean[conversions.size()];
        for (int c = 0; c < active.length; c++) active[c] = !excluded.contains(conversions.get(c).id());
    }

    private boolean active(int c) {
        return active != null ? active[c] : !excluded.contains(conversions.get(c).id());
    }

    /** Queues a conversion by the value it would give its outputs, so the cheapest routes settle first. */
    private void push(CostQueue queue, int c, double[] v) {
        double cost = cost(c, v);
        if (Double.isInfinite(cost)) return;
        double made = 0;
        for (double a : outAmt[c]) made += a;
        queue.push(c, made > 0 ? cost / made : cost);
    }

    private Result attempt(Map<String, Double> hints, Map<String, Double> pins) {
        double[] v = new double[nodes];
        int[] via = new int[nodes];
        int[] updates = new int[nodes];
        boolean[] pinned = new boolean[nodes];
        Arrays.fill(v, Double.POSITIVE_INFINITY);
        Arrays.fill(via, -1);
        hints.forEach((name, value) -> {
            Integer n = graph.find(name);
            if (n != null && value >= 0) v[n] = Math.min(v[n], quantize(n, value));
        });
        pins.forEach((name, value) -> {
            Integer n = graph.find(name);
            if (n != null) {
                v[n] = value;
                pinned[n] = true;
            }
        });
        int total = conversions.size();
        refreshActive();
        double[] start = WATCH_LOWER.isEmpty() ? null : v.clone();
        boolean[] reported = start == null ? null : new boolean[nodes];
        stuck = new boolean[nodes];
        CostQueue queue = new CostQueue(total);
        int cuts = 0;
        for (int c = 0; c < total; c++) if (active[c]) push(queue, c, v);
        while (!queue.isEmpty()) {
            int c = queue.poll();
            if (c < 0) break;
            double cost = cost(c, v);
            if (Double.isInfinite(cost)) continue;
            int[] o = out[c];
            double[] a = outAmt[c];
            boolean loot = kinds[c] == Conversion.Kind.LOOT;
            if (loot && noLoot) continue;
            boolean late = guardPhase && deferred != null && deferred[c];
            if (guardPhase && lootBlocked != null) for (int i : in[c]) late |= !lootBlocked[i];
            for (int k = 0; k < o.length; k++) {
                int node = o[k];
                if (pinned[node] || stuck[node] || unpriceable != null && unpriceable[node] || (loot || late) && lootBlocked != null && lootBlocked[node]) continue;
                if (leftoverVia != null && o.length > 1 && !loot && leftoverVia[node] != c) continue;
                // Credit byproducts priced by another route; never ones this conversion priced itself, or the
                // leftover for a late output can shrink to nothing. Loot outputs are bounded independently.
                double others = 0;
                if (!loot) {
                    for (int j = 0; j < o.length; j++) {
                        if (j == k || o[j] == node) continue;
                        double vj = v[o[j]];
                        if (!Double.isInfinite(vj) && via[o[j]] != c) others += a[j] * vj;
                    }
                }
                double remaining = cost - others;
                if (remaining <= 0 || remaining < cost * MIN_SHARE) continue;
                double candidate = quantize(node, remaining / a[k]);
                if (candidate < v[node] * (1 - SETTLE) || Double.isInfinite(v[node])) {
                    if (start != null && !reported[node] && !Double.isInfinite(start[node]) && candidate < 0.9 * start[node] && WATCH_LOWER.contains(graph.name(node))) {
                        reported[node] = true;
                        StringBuilder sb = new StringBuilder(String.format("lowered %s %.6g -> %.6g by %s:", graph.name(node), start[node], candidate, conversions.get(c).id()));
                        for (int i = 0; i < in[c].length; i++) sb.append(String.format(" %s x%.4g = %.6g (start %.6g)", graph.name(in[c][i]), inAmt[c][i], v[in[c][i]], start[in[c][i]]));
                        System.err.println(sb);
                    }
                    v[node] = candidate;
                    via[node] = c;
                    if (++updates[node] > limit() && frozen) stuck[node] = true;
                    else if (updates[node] > limit()) {
                        // Cut every runaway loop this attempt meets, then restart once with clean values.
                        if (breakCycles(node, updates, v, via) && ++cuts >= CUTS_PER_ATTEMPT) return null;
                        updates[node] = 0;
                    }
                    for (int consumer : consumers[node]) if (active[consumer]) push(queue, consumer, v);
                }
            }
        }
        if (cuts > 0 || !repair(v, via, pinned)) return null;
        return new Result(v, via);
    }

    double cost(int c, double[] v) {
        double sum = 0;
        int[] i = in[c];
        double[] a = inAmt[c];
        for (int k = 0; k < i.length; k++) {
            double value = v[i[k]];
            if (Double.isInfinite(value)) return Double.POSITIVE_INFINITY;
            sum += a[k] * value;
        }
        return sum;
    }

    double produced(int c, double[] v) {
        double sum = 0;
        for (int k = 0; k < out[c].length; k++) {
            double value = v[out[c][k]];
            if (!Double.isInfinite(value)) sum += outAmt[c][k] * value;
        }
        return sum;
    }

    /**
     * Feasibility pass for published values: {@code fixed} nodes (published items) keep their values; every other
     * node starts from {@code v} and only falls. A violated conversion lowers its non-fixed outputs when that alone
     * balances it, preferring what {@code via} says it priced. Conversions still violated afterwards gain at the
     * fixed values, and only lowering a fixed value can fix them. Unlike a fresh min-cost solve, no byproduct is
     * credited above a value it can actually hold, so joint products (a melt giving two fluids) are judged exactly.
     */
    public void settle(double[] v, int[] via, boolean[] fixed, boolean[] energy) {
        int total = conversions.size();
        refreshActive();
        double[] start = WATCH_LOWER.isEmpty() ? null : v.clone();
        boolean[] reported = start == null ? null : new boolean[nodes];
        boolean[] queued = new boolean[total];
        int[] lowered = new int[nodes];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int c = 0; c < total; c++) {
            if (active[c] && kinds[c] != Conversion.Kind.LOOT) {
                queue.add(c);
                queued[c] = true;
            }
        }
        while (!queue.isEmpty()) {
            int c = queue.poll();
            queued[c] = false;
            double cost = cost(c, v);
            if (Double.isInfinite(cost)) continue;
            boolean makesEnergy = false;
            for (int o : out[c]) if (energy[o] && v[o] > 0) makesEnergy = true;
            if (makesEnergy) continue;
            double made = produced(c, v);
            if (made <= cost * (1 + 1e-12)) continue;
            double excess = made - cost, own = 0, free = 0;
            for (int k = 0; k < out[c].length; k++) {
                int node = out[c][k];
                if (fixed[node] || energy[node] || lowered[node] > SETTLE_LOWERINGS || Double.isInfinite(v[node]) || v[node] == 0) continue;
                free += outAmt[c][k] * v[node];
                if (via != null && via[node] == c) own += outAmt[c][k] * v[node];
            }
            // Lowering only helps when the free outputs carry the whole excess; otherwise a fixed value is too high.
            if (free < excess) continue;
            boolean ownOnly = own >= excess;
            double factor = ownOnly ? (own - excess) / own : (free - excess) / free;
            for (int k = 0; k < out[c].length; k++) {
                int node = out[c][k];
                if (fixed[node] || energy[node] || lowered[node] > SETTLE_LOWERINGS || Double.isInfinite(v[node]) || v[node] == 0) continue;
                if (ownOnly && via[node] != c) continue;
                v[node] *= factor;
                lowered[node]++;
                for (int consumer : consumers[node]) {
                    if (!queued[consumer] && active[consumer] && kinds[consumer] != Conversion.Kind.LOOT) {
                        queued[consumer] = true;
                        queue.add(consumer);
                    }
                }
            }
        }
    }

    /** A node lowered this often in one settle is in a loop that loses value; leave it for the publisher. */
    private static final int SETTLE_LOWERINGS = 200;

    /** Lowers outputs of every conversion that produces more value than it consumes. */
    private boolean repair(double[] v, int[] via, boolean[] pinned) {
        boolean freeCut = false;
        long repairOps = 0;
        int total = conversions.size();
        boolean[] queued = new boolean[total];
        int[] lowered = new int[nodes];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int c = 0; c < total; c++) {
            if (active(c)) {
                queue.add(c);
                queued[c] = true;
            }
        }
        while (!queue.isEmpty()) {
            int c = queue.poll();
            queued[c] = false;
            if (kinds[c] == Conversion.Kind.LOOT) continue;
            double cost = cost(c, v);
            if (Double.isInfinite(cost)) continue;
            boolean makesPinned = false;
            for (int o : out[c]) if (pinned[o] && v[o] > 0) makesPinned = true;
            // A fuel burning into pinned energy gains by design (time has a price); there is nothing to lower.
            if (makesPinned) continue;
            double made = produced(c, v);
            // On the integer grid a lowering costs a whole unit, so only gains beyond the settle slack are repaired:
            // smaller ones are routes the fixpoint left within SETTLE of their inputs, not value.
            if (made <= cost * REPAIR_GAIN) continue;
            double excess = made - cost;
            double own = 0, free = 0, smooth = 0;
            for (int k = 0; k < out[c].length; k++) {
                int node = out[c][k];
                if (pinned[node] || Double.isInfinite(v[node]) || v[node] == 0) continue;
                free += outAmt[c][k] * v[node];
                if (via[node] == c) own += outAmt[c][k] * v[node];
                if (quantum > 0 && !itemNode[node]) smooth += outAmt[c][k] * v[node];
            }
            if (free <= 0) continue;
            // Lower what this conversion priced first; only then the outputs other routes priced. On the integer grid
            // a fluid or block absorbs a fraction where an item would lose a whole unit: emptying a floored bucket
            // lowers the fluid, not the shared empty bucket.
            boolean ownOnly = own >= excess;
            boolean smoothOnly = !ownOnly && smooth >= excess;
            double factor = ownOnly ? (own - excess) / own
                    : smoothOnly ? (smooth - excess) / smooth : Math.max(0, (free - excess) / free);
            if (factor < FREE && (frozen || protectedEnergy(c))) continue;
            if (factor < FREE) {
                // Water-fed fuel loops and similar: outputs worth far more than every input. Cut the conversion and
                // report it; lowering its outputs to nothing would zero energy or whole trees of items instead.
                Conversion conv = conversions.get(c);
                active[c] = false;
                if (excluded.add(conv.id())) {
                    dupeReports.add(String.format("excluded %s [%s]: outputs worth %.3g× its inputs",
                            conv.id(), conv.type(), cost > 0 ? made / cost : Double.POSITIVE_INFINITY));
                    freeCut = true;
                }
                continue;
            }
            for (int k = 0; k < out[c].length; k++) {
                int node = out[c][k];
                if (pinned[node] || stuck[node] || Double.isInfinite(v[node]) || v[node] == 0) continue;
                if (ownOnly && via[node] != c || smoothOnly && itemNode[node]) continue;
                if (!WATCH_LOWER.isEmpty() && WATCH_LOWER.contains(graph.name(node))) {
                    StringBuilder sb = new StringBuilder(String.format("repair%s lowered %s %.6g -> %.6g by %s (gain %.4g):", guardPhase ? "[pass]" : "", graph.name(node), v[node], v[node] * factor, conversions.get(c).id(), made / cost));
                    for (int i = 0; i < in[c].length; i++) sb.append(String.format(" %s x%.4g = %.6g", graph.name(in[c][i]), inAmt[c][i], v[in[c][i]]));
                    System.err.println(sb);
                }
                v[node] = quantize(node, v[node] * factor);
                via[node] = c;
                if (++repairOps > 50L * nodes) {
                    throw new IllegalStateException("EMC repair did not settle after " + repairOps + " lowerings; last at "
                            + graph.name(node) + " via " + conversions.get(c).id());
                }
                if (++lowered[node] > limit() && frozen) stuck[node] = true;
                else if (lowered[node] > limit()) {
                    // A node lowered again and again sits on, or downstream of, a loop that gains just above the
                    // repair threshold. Trace it at that threshold, so the loop itself is cut; a downstream recipe
                    // that is only passing the lowering on is never cut (that once cut 5,911 innocent recipes).
                    double saved = cycleGain;
                    cycleGain = REPAIR_GAIN;
                    try {
                        if (breakCycles(node, lowered, v, via)) freeCut = true;
                    } finally {
                        cycleGain = saved;
                    }
                    lowered[node] = 0;
                }
                for (int consumer : consumers[node]) {
                    if (!queued[consumer] && active(consumer)) {
                        queued[consumer] = true;
                        queue.add(consumer);
                    }
                }
            }
        }
        if (freeCut) attemptLog.add("repair cut conversions worth over " + (int) (1 / FREE) + "x their inputs; dupes now " + dupeReports.size());
        return !freeCut;
    }

    private final List<String> attemptLog = new ArrayList<>();

    /** Breaks the cycle through {@code start} and every other cycle that is visibly running away too. */
    private boolean breakCycles(int start, int[] counts, double[] v, int[] via) {
        int before = excluded.size();
        int reports = dupeReports.size();
        breakCycle(start, v, via);
        int extra = 0;
        for (int n = 0; n < nodes && extra < 64; n++) {
            if (n != start && counts[n] > UPDATE_LIMIT / 2) {
                int size = excluded.size();
                breakCycle(n, v, via);
                if (excluded.size() > size) extra++;
            }
        }
        if (excluded.size() == before && ++quietRunaways % 200 == 0) breakRunawayComponents(counts, v, quietRunaways >= QUIET_LIMIT);
        if (excluded.size() > before) attemptLog.add(graph.name(start) + " via " + (via[start] >= 0 ? conversions.get(via[start]).id() : "hint") + " cut "
                + (excluded.size() - before) + (dupeReports.size() > reports ? " (" + dupeReports.get(dupeReports.size() - 1) + ")" : ""));
        if (excluded.size() > before) {
            quietRunaways = 0;
            return true;
        }
        // No loop with a real gain: a deep chain still settling (dozens of lever variants re-priced every time cobble
        // drops). Reset the counter and keep going instead of cutting an innocent recipe.
        return false;
    }

    /**
     * Fallback when following the value pointers does not close a loop: every strongly connected group of
     * runaway nodes loses its most profitable conversion, so each failed attempt always makes progress.
     */
    private void breakRunawayComponents(int[] counts, double[] v, boolean force) {
        int threshold = UPDATE_LIMIT / 4;
        List<List<int[]>> edges = new ArrayList<>(nodes);
        for (int i = 0; i < nodes; i++) edges.add(null);
        for (int c = 0; c < conversions.size(); c++) {
            if (!active(c)) continue;
            for (int i : in[c]) {
                if (counts[i] <= threshold) continue;
                for (int o : out[c]) {
                    if (counts[o] <= threshold) continue;
                    if (edges.get(i) == null) edges.set(i, new ArrayList<>());
                    edges.get(i).add(new int[]{o, c});
                }
            }
        }
        int[] comp = stronglyConnected(edges);
        Map<Integer, Integer> worst = new HashMap<>();
        Map<Integer, Double> worstGain = new HashMap<>();
        for (int i = 0; i < nodes; i++) {
            if (edges.get(i) == null) continue;
            for (int[] e : edges.get(i)) {
                if (comp[i] < 0 || comp[i] != comp[e[0]]) continue;
                int c = e[1];
                if (conversions.get(c).isChoice() || excluded.contains(conversions.get(c).id()) || protectedEnergy(c)) continue;
                double cost = cost(c, v);
                double gain = cost > 0 ? produced(c, v) / cost : Double.POSITIVE_INFINITY;
                if (!force && gain < cycleGain) continue;
                // Fuel burns go first, as in breakCycle.
                if (fuelBurn(c)) gain = Double.MAX_VALUE;
                if (gain > worstGain.getOrDefault(comp[i], -1.0)) {
                    worstGain.put(comp[i], gain);
                    worst.put(comp[i], c);
                }
            }
        }
        for (Map.Entry<Integer, Integer> e : worst.entrySet()) {
            int c = e.getValue();
            Conversion removed = conversions.get(c);
            if (active != null) active[c] = false;
            if (excluded.add(removed.id())) {
                dupeReports.add("excluded " + removed.id() + " [" + removed.type() + "] from runaway group (gain "
                        + String.format("%.4f", worstGain.get(e.getKey())) + ")");
            }
        }
    }

    /** Tarjan's algorithm, iterative; returns a component id per node, -1 for nodes in no non-trivial component. */
    private int[] stronglyConnected(List<List<int[]>> edges) {
        int[] index = new int[nodes], low = new int[nodes], comp = new int[nodes];
        Arrays.fill(index, -1);
        Arrays.fill(comp, -1);
        boolean[] onStack = new boolean[nodes];
        int[] stack = new int[nodes];
        int sp = 0, counter = 0, compId = 0;
        int[] callNode = new int[nodes], callEdge = new int[nodes];
        for (int root = 0; root < nodes; root++) {
            if (edges.get(root) == null || index[root] >= 0) continue;
            int depth = 0;
            callNode[0] = root;
            callEdge[0] = 0;
            index[root] = low[root] = counter++;
            stack[sp++] = root;
            onStack[root] = true;
            while (depth >= 0) {
                int node = callNode[depth];
                List<int[]> out = edges.get(node);
                if (out != null && callEdge[depth] < out.size()) {
                    int next = out.get(callEdge[depth]++)[0];
                    if (index[next] < 0) {
                        index[next] = low[next] = counter++;
                        stack[sp++] = next;
                        onStack[next] = true;
                        depth++;
                        callNode[depth] = next;
                        callEdge[depth] = 0;
                    } else if (onStack[next]) {
                        low[node] = Math.min(low[node], index[next]);
                    }
                } else {
                    if (low[node] == index[node]) {
                        int size = 0, top = sp;
                        while (true) {
                            int w = stack[--sp];
                            onStack[w] = false;
                            size++;
                            if (w == node) break;
                        }
                        boolean selfLoop = false;
                        if (size == 1 && out != null) for (int[] e : out) if (e[0] == node) selfLoop = true;
                        if (size > 1 || selfLoop) for (int k = sp; k < top; k++) comp[stack[k]] = compId;
                        compId++;
                    }
                    depth--;
                    if (depth >= 0) low[callNode[depth]] = Math.min(low[callNode[depth]], low[node]);
                }
            }
        }
        return comp;
    }

    private void breakCycle(int start, double[] v, int[] via) {
        Map<Integer, Integer> seen = new LinkedHashMap<>();
        List<Integer> path = new ArrayList<>();
        int node = start;
        while (node >= 0 && !seen.containsKey(node) && via[node] >= 0) {
            seen.put(node, path.size());
            int c = via[node];
            path.add(c);
            int next = -1;
            double best = -1;
            for (int k = 0; k < in[c].length; k++) {
                double contribution = inAmt[c][k] * v[in[c][k]];
                if (contribution > best) {
                    best = contribution;
                    next = in[c][k];
                }
            }
            node = next;
        }
        if (node < 0 || !seen.containsKey(node)) return;
        List<Integer> cycle = path.subList(seen.get(node), path.size());
        // A cycle that already lost a conversion this attempt is broken; tracing it again would cut a second one.
        for (int c : cycle) if (excluded.contains(conversions.get(c).id())) return;
        int worst = -1;
        double worstGain = -1;
        StringBuilder chain = new StringBuilder();
        for (int c : cycle) {
            Conversion conv = conversions.get(c);
            if (conv.isChoice() || excluded.contains(conv.id())) continue;
            double cost = cost(c, v);
            double gain = cost > 0 ? produced(c, v) / cost : Double.POSITIVE_INFINITY;
            if (gain > worstGain) {
                worstGain = gain;
                worst = c;
            }
            if (!chain.isEmpty()) chain.append(" -> ");
            chain.append(conv.id()).append(" [").append(conv.type()).append(']');
        }
        if (worst < 0 || worstGain < cycleGain) return;
        // A loop through a fuel burn is perpetual energy: drop that fuel from pricing time, which costs no item a
        // route. The reference energy derivations (coal to FE, mana, source) are never cut.
        int fuel = -1, fallback = -1;
        double fallbackGain = -1;
        for (int c : cycle) {
            Conversion conv = conversions.get(c);
            if (conv.isChoice() || excluded.contains(conv.id())) continue;
            if (fuelBurn(c) && fuel < 0) fuel = c;
            if (protectedEnergy(c)) continue;
            double cost = cost(c, v);
            double gain = cost > 0 ? produced(c, v) / cost : Double.POSITIVE_INFINITY;
            if (gain > fallbackGain) {
                fallbackGain = gain;
                fallback = c;
            }
        }
        worst = fuel >= 0 ? fuel : fallback;
        if (worst < 0) return;
        Conversion removed = conversions.get(worst);
        if (active != null) active[worst] = false;
        excluded.add(removed.id());
        dupeReports.add("excluded " + removed.id() + " [" + removed.type() + "] from cycle: " + chain);
    }

    /** A fuel burning into furnace ticks. */
    private boolean fuelBurn(int c) {
        return kinds[c] == Conversion.Kind.ENERGY && conversions.get(c).id().startsWith("fuel:");
    }

    /** A reference energy derivation (furnace ticks to FE, mana, source...): the energy convention itself. */
    private boolean protectedEnergy(int c) {
        return kinds[c] == Conversion.Kind.ENERGY && conversions.get(c).id().startsWith("energy:");
    }

    public int[] inputs(int c) {
        return in[c];
    }

    public double[] inputAmounts(int c) {
        return inAmt[c];
    }

    public int[] outputs(int c) {
        return out[c];
    }

    public double[] outputAmounts(int c) {
        return outAmt[c];
    }

    public int[] consumers(int node) {
        return consumers[node];
    }

    public Map<String, Double> named(double[] v) {
        Map<String, Double> m = new HashMap<>();
        for (int i = 0; i < nodes; i++) if (!Double.isInfinite(v[i])) m.put(graph.name(i), v[i]);
        return m;
    }
}
