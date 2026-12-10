package art.arcane.auram.emc.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Turns solved real values into integer internal units ({@code precision} units per displayed EMC) and
 * repairs rounding until no conversion produces more published value than its inputs cost.
 *
 * <p>Input costs are <b>shadow prices</b>: the cheapest way to make each node from published (buyable)
 * items. Unpublished intermediates, energy and choice nodes are re-derived from published values on
 * every round, so a route through an unpriced intermediate is checked like any direct one.</p>
 */
public final class Publisher {
    /**
     * Relative slack a recipe may show before it counts as a gain: twice the solver's settle threshold, since a shadow
     * price can sit that far above its cheapest route. Without it a 1432 EMC hydrogen bucket emptying into fluid
     * priced 1e-6 high shaves the empty bucket it hands back by a unit every round.
     */
    public static final double TOLERANCE = 2 * EconomySolver.SETTLE;
    private static final int MAX_ROUNDS = 60;
    private static final String WATCH = System.getProperty("auram.emc.watch");
    private static final String WATCH_SHADOW = System.getProperty("auram.emc.watchShadow");
    private static final int DUMP_ROUND = Integer.getInteger("auram.emc.dumpRound", -1);

    private final EconomyModel model;
    public final long precision;
    public final Map<String, Long> units = new TreeMap<>();
    public int rounds;
    public int restarts;
    public int lowered;
    public double[] shadow;
    private int[] shadowVia;
    /** Conversion that set each value in the integer pass: a repair lowers what the violating recipe priced first. */
    public int[] passVia;
    /** Guessed (soft) items withdrawn because a recipe contradicted them, with the recipe. */
    public final Map<String, String> withdrawn = new TreeMap<>();
    /** Last conversion that lowered each published item during repair, with its gain at the time. */
    public final Map<String, String> loweredBy = new HashMap<>();

    public Publisher(EconomyModel model) {
        this.model = model;
        this.precision = model.config.precision;
    }

    /** Rounds in which an item may be lowered before the loop doing it counts as a dupe at published values. */
    private static final int RATCHET_ROUNDS = 10;
    private static final int MAX_RESTARTS = 20;
    private final Map<String, Integer> lowerRounds = new HashMap<>();
    private boolean ratchetCut;
    public final List<String> ratchetCuts = new java.util.ArrayList<>();

    public Map<String, Long> publish() {
        return publishFrozen();
    }

    private Map<String, Long> publishFrozen() {
        for (int restart = 0; restart < MAX_RESTARTS; restart++) {
            restarts = restart;
            units.clear();
            withdrawn.clear();
            lowerRounds.clear();
            ratchetCut = false;
            EconomyGraph graph = model.graph;
            double[] v = integerPass();
            passValues = v;
            shadow = null;
            if (WATCH != null && graph.find(WATCH) != null) {
                int w = graph.find(WATCH);
                int via = passVia[w];
                System.err.printf("pass %d: %s = %.9g via %s (model %.9g)%n", restart, WATCH, v[w],
                        via < 0 ? "bound" : graph.conversions().get(via).id(), model.result.value[w]);
                java.util.Set<Integer> seen = new java.util.HashSet<>();
                for (int n = w, d = 0; n >= 0 && d < 14 && seen.add(n); d++) {
                    int pv = passVia[n];
                    StringBuilder sb = new StringBuilder(String.format("  chain %s = %.9g (model %.9g, lootBlocked %s) <- %s", graph.name(n), v[n],
                            model.result.value[n], model.solver.lootBlocked == null ? "-" : model.solver.lootBlocked[n], pv < 0 ? "bound" : graph.conversions().get(pv).id()));
                    int next = -1;
                    double top = -1;
                    if (pv >= 0) for (Term t : graph.conversions().get(pv).inputs()) {
                        int i = graph.find(t.node());
                        sb.append(String.format(" %s x%.4g = %.6g;", t.node(), t.amount(), v[i]));
                        if (t.amount() * v[i] > top && !t.node().startsWith("e:")) { top = t.amount() * v[i]; next = i; }
                    }
                    System.err.println(sb);
                    n = next;
                }
                for (int c = 0; c < graph.conversions().size(); c++) {
                    boolean makes = false;
                    for (int o : model.solver.outputs(c)) makes |= o == w;
                    if (!makes) continue;
                    StringBuilder sb = new StringBuilder("  producer " + graph.conversions().get(c).id() + " excluded=" + model.solver.excluded.contains(graph.conversions().get(c).id()) + ":");
                    for (int i : model.solver.inputs(c)) sb.append(' ').append(graph.name(i)).append('=').append(String.format("%.9g", v[i]));
                    System.err.println(sb);
                }
            }
            for (int n = 0; n < graph.size(); n++) {
                String name = graph.name(n);
                if (!EconomyGraph.isItem(name) || Double.isInfinite(v[n]) || !model.config.publishable(name.substring(2))) continue;
                long u = (long) Math.floor(v[n] * precision + 1e-9);
                if (u >= 1) units.put(name, u);
            }
            for (rounds = 1; rounds <= MAX_ROUNDS; rounds++) {
                shadow = shadowPrices();
                if (WATCH_SHADOW != null) traceShadow(WATCH_SHADOW);
                if (repairRound() == 0 || ratchetCut) break;
            }
            // A cut loop had already dragged values down; start again from the solved values without it.
            if (!ratchetCut) break;
        }
        // Flooring can push a cheap fuel past the energy slack; its burn is an energy farm like the solve's.
        model.cutEnergyFarms(shadowPrices());
        model.cutGenerators(shadowPrices());
        return units;
    }

    /**
     * Re-derives every value on the integer grid, with the solved values as upper bounds: an output is floored from
     * floored inputs, so tight recipes stay balanced instead of each value being floored alone and repaired after.
     */
    private double[] integerPass() {
        EconomySolver solver = model.solver;
        Map<String, Double> bounds = new HashMap<>();
        double[] v = model.result.value;
        // Only items carry their solved value in: fluids, blocks, tags and energy are re-derived from items exactly as
        // the shadow prices derive them, so the audit sees the same intermediate costs the pass priced against.
        for (int n = 0; n < v.length; n++) {
            String name = model.graph.name(n);
            if (!Double.isInfinite(v[n]) && EconomyGraph.isItem(name)) bounds.put(name, v[n]);
        }
        // A multi-output recipe may only price, on the grid, the outputs the model priced through it. Leftover
        // pricing would otherwise find byproduct routes the model never used (a blood cake returning a bucket priced
        // the bucket at 0.0007 EMC, then molten iron and iron through bucket emptying).
        solver.quantum = 1.0 / precision;
        solver.noLoot = true;
        solver.guardPhase = true;
        solver.leftoverVia = model.result.via;
        solver.unpriceable = new boolean[v.length];
        for (String name : model.droppedSoft) {
            Integer n = model.graph.find(name);
            if (n != null && Double.isInfinite(v[n])) solver.unpriceable[n] = true;
        }
        try {
            EconomySolver.Result r = solver.solve(bounds, model.pins);
            passVia = r.via;
            return r.value;
        } finally {
            solver.quantum = 0;
            solver.noLoot = false;
            solver.guardPhase = false;
            solver.leftoverVia = null;
            solver.unpriceable = null;
        }
    }

    /** Values of every node when only published items can be bought: published items are pinned. */
    public double[] shadowPrices() {
        EconomyGraph graph = model.graph;
        double[] s = (shadow != null ? shadow : passValues).clone();
        boolean[] fixed = new boolean[graph.size()], energy = new boolean[graph.size()];
        units.forEach((name, u) -> {
            int n = graph.find(name);
            s[n] = u / (double) precision;
            fixed[n] = true;
        });
        model.pins.forEach((name, value) -> {
            Integer n = graph.find(name);
            if (n == null) return;
            s[n] = value;
            energy[n] = true;
        });
        // Items the condenser cannot buy (withdrawn guesses, values under a unit) are intermediates like fluids:
        // they keep the pass value and may only fall.
        model.solver.settle(s, passVia, fixed, energy);
        shadowVia = passVia;
        return s;
    }

    /** Every node's value from the integer pass: where shadow prices start each restart. */
    public double[] passValues;

    private void traceShadow(String name) {
        Integer n = model.graph.find(name);
        StringBuilder sb = new StringBuilder("shadow r" + rounds + ":");
        for (int d = 0; n != null && d < 6; d++) {
            int via = shadowVia[n];
            sb.append(' ').append(model.graph.name(n)).append('=').append(String.format("%.7g", shadow[n]));
            if (units.containsKey(model.graph.name(n)) || via < 0) break;
            Conversion conv = model.graph.conversions().get(via);
            sb.append(" <- ").append(conv.id()).append(" [");
            int best = -1;
            double bestCost = -1;
            for (Term t : conv.inputs()) {
                int i = model.graph.find(t.node());
                sb.append(t.node()).append('x').append(t.amount()).append('=').append(String.format("%.7g", shadow[i])).append(' ');
                if (t.amount() * shadow[i] > bestCost) {
                    bestCost = t.amount() * shadow[i];
                    best = i;
                }
            }
            sb.append(']');
            n = best;
        }
        System.err.println(sb);
    }

    /** Published soft items that set this conversion's outputs or (through shadow routes) its input costs. */
    private List<String> softSources(int c) {
        EconomySolver solver = model.solver;
        List<String> found = new java.util.ArrayList<>();
        for (int o : solver.outputs(c)) {
            String name = model.graph.name(o);
            if (model.soft != null && model.soft[o] && units.containsKey(name)) found.add(name);
        }
        if (!found.isEmpty()) return found;
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int i : solver.inputs(c)) softInputs(i, 0, seen, found);
        return found;
    }

    private void softInputs(int node, int depth, java.util.Set<Integer> seen, List<String> found) {
        if (model.soft == null || depth > 8 || !seen.add(node)) return;
        String name = model.graph.name(node);
        if (units.containsKey(name)) {
            if (model.soft[node]) found.add(name);
            return;
        }
        int via = shadowVia == null ? -1 : shadowVia[node];
        if (via < 0) return;
        for (int i : model.solver.inputs(via)) softInputs(i, depth + 1, seen, found);
    }

    private int repairRound() {
        EconomySolver solver = model.solver;
        List<Conversion> conversions = model.graph.conversions();
        int changed = 0;
        for (int c = 0; c < conversions.size(); c++) {
            Conversion conv = conversions.get(c);
            // Loot inputs (a kill, an opened chest) cannot be condensed, so they bound each output on its own.
            if (conv.isChoice() || conv.kind() == Conversion.Kind.LOOT || solver.excluded.contains(conv.id())) continue;
            if (model.energyFarm(conv)) {
                continue;
            }
            double cost = solver.cost(c, shadow);
            if (Double.isInfinite(cost)) continue;
            int[] out = solver.outputs(c);
            double[] amt = solver.outputAmounts(c);
            double published = 0, other = 0;
            for (int k = 0; k < out.length; k++) {
                Long u = units.get(model.graph.name(out[k]));
                if (u != null) published += amt[k] * u / (double) precision;
                else if (!Double.isInfinite(shadow[out[k]])) other += amt[k] * shadow[out[k]];
            }
            if (published <= 0 || published + other <= cost * (1 + TOLERANCE)) continue;
            List<String> guesses = softSources(c);
            if (!guesses.isEmpty()) {
                // A guess (inferred or chest-priced) contradicts a recipe: withdraw the guess, not the real values.
                for (String name : guesses) {
                    units.remove(name);
                    withdrawn.put(name, String.format("%s [%s] gain %.4f", conv.id(), conv.type(), (published + other) / cost));
                    if (name.equals(WATCH)) System.err.printf("round %d: %s withdrawn by %s%n", rounds, name, conv.id());
                }
                changed += guesses.size();
                continue;
            }
            // Lower what this recipe priced first: a byproduct like the empty bucket a fluid recipe hands back is
            // priced by its own recipe, and shaving it here would drag down every recipe that uses buckets.
            double excess = published + other - cost, own = 0;
            for (int k = 0; k < out.length; k++) {
                Long u = units.get(model.graph.name(out[k]));
                if (u != null && passVia != null && passVia[out[k]] == c) own += amt[k] * u / (double) precision;
            }
            boolean ownOnly = own >= excess;
            double factor = ownOnly ? (own - excess) / own : Math.max(0, (cost - other) / published);
            if (DUMP_ROUND == rounds) System.err.printf("dump %d/%d %.4f %s [%s] published %.5g other %.5g cost %.5g%n",
                    restarts, rounds, (published + other) / cost, conv.id(), conv.type(), published, other, cost);
            for (int k = 0; k < out.length; k++) {
                String name = model.graph.name(out[k]);
                Long u = units.get(name);
                if (u == null || ownOnly && passVia[out[k]] != c) continue;
                long next = (long) Math.floor(u * factor + 1e-6);
                if (next >= u) next = u - 1;
                if (lowerRounds.merge(name, 1, Integer::sum) > RATCHET_ROUNDS && !conv.isChoice()
                        && solver.excluded.add(conv.id())) {
                    // Lowered round after round: a loop that still gains at published values. Cut it like a dupe.
                    String report = "excluded " + conv.id() + " [" + conv.type() + "]: kept lowering " + name
                            + " at published values (gain " + String.format("%.4f", (published + other) / cost) + ")";
                    solver.dupeReports.add(report);
                    ratchetCuts.add(report);
                    ratchetCut = true;
                }
                if (next < 1) units.remove(name);
                else units.put(name, next);
                if (name.equals(WATCH)) System.err.printf("round %d: %s %d -> %d by %s [%s] published %.5g other %.5g cost %.5g%n",
                        rounds, name, u, next, conv.id(), conv.type(), published, other, cost);
                loweredBy.put(name, String.format("%s [%s] gain %.4f (published %.4g + other %.4g vs cost %.4g)",
                        conv.id(), conv.type(), (published + other) / cost, published, other, cost));
                changed++;
                lowered++;
            }
        }
        return changed;
    }

    public double published(String name) {
        Long u = units.get(name);
        return u == null ? Double.NaN : u / (double) precision;
    }
}
