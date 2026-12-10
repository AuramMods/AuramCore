package art.arcane.auram.emc.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Checks the published values against every modeled conversion. A conversion is an exploit when its
 * published outputs are worth more than its inputs cost to buy (shadow prices). The strict list must be
 * empty before a release.
 */
public final class Audit {
    /** Gains within the solver's settle slack are float noise, not value (see {@link Publisher#TOLERANCE}). */
    public static final double STRICT = 1 + Publisher.TOLERANCE;

    public record Finding(String id, String type, double cost, double made, double gain, String detail) {
    }

    public record Gap(String item, String reason) {
    }

    private final EconomyModel model;
    private final Publisher publisher;
    public final List<Finding> exploits = new ArrayList<>();
    public final List<Finding> nearMisses = new ArrayList<>();
    public final List<Gap> gaps = new ArrayList<>();
    public final Map<String, int[]> coverageByMod = new TreeMap<>();
    public int obtainable;
    public int priced;
    public final List<String> lowPrecision = new ArrayList<>();
    public final List<String> exchangePaths = new ArrayList<>();
    /** Fuel burns into up to 1 / 0.85 of the fuel's value: energy-convention warnings within the condenser slack. */
    public final List<String> energyFarms = new ArrayList<>();
    public final Map<String, Integer> gapReasons = new TreeMap<>();

    public Audit(EconomyModel model, Publisher publisher) {
        this.model = model;
        this.publisher = publisher;
    }

    public Audit run() {
        double[] shadow = publisher.shadow = publisher.shadowPrices();
        EconomySolver solver = model.solver;
        List<Conversion> conversions = model.graph.conversions();
        for (int c = 0; c < conversions.size(); c++) {
            Conversion conv = conversions.get(c);
            // Loot inputs (a kill, an opened chest) cannot be condensed, so they bound each output on its own.
            if (conv.isChoice() || conv.kind() == Conversion.Kind.LOOT || solver.excluded.contains(conv.id())) continue;
            boolean burn = model.energyFarm(conv);
            if (burn) {
                // A fuel burn within the condenser slack is an energy-convention warning; above it, an exploit.
                double fc = solver.cost(c, shadow);
                double made = solver.produced(c, shadow);
                if (Double.isInfinite(fc) || made <= fc * STRICT) continue;
                if (made <= fc * EconomyModel.ENERGY_SLACK * STRICT) {
                    energyFarms.add(conv.id());
                    continue;
                }
            }
            double cost = solver.cost(c, shadow);
            if (Double.isInfinite(cost)) continue;
            double made = 0;
            int[] out = solver.outputs(c);
            StringBuilder detail = new StringBuilder();
            for (int k = 0; k < out.length; k++) {
                String name = model.graph.name(out[k]);
                double amt = solver.outputAmounts(c)[k];
                double value = publisher.units.containsKey(name) ? publisher.published(name) : shadow[out[k]];
                if (Double.isInfinite(value)) continue;
                made += amt * value;
                if (publisher.units.containsKey(name)) detail.append(String.format("%s x%.4g @ %s; ", name, amt, EmcFormat.plain(publisher.units.get(name), publisher.precision)));
            }
            if (made <= 0) continue;
            double gain = cost > 0 ? made / cost : Double.POSITIVE_INFINITY;
            Finding f = new Finding(conv.id(), conv.type(), cost, made, gain, detail.toString());
            if (gain > STRICT) exploits.add(f);
            else if (gain > 0.999 && cost > 0) nearMisses.add(f);
        }
        exploits.sort(Comparator.comparingDouble(Finding::gain).reversed());
        computeCoverage();
        exchangePaths();
        return this;
    }

    private void computeCoverage() {
        EconomyGraph graph = model.graph;
        Set<String> produced = new HashSet<>();
        for (Conversion conv : graph.conversions()) {
            if (conv.isChoice() || model.solver.excluded.contains(conv.id())) continue;
            for (Term t : conv.outputs()) if (EconomyGraph.isItem(t.node())) produced.add(t.node());
        }
        for (String h : model.hints.keySet()) if (EconomyGraph.isItem(h)) produced.add(h);
        for (String item : model.registry.items) {
            String node = "i:" + item;
            if (item.equals("minecraft:air") || !model.config.publishable(item)) continue;
            boolean obtainableItem = produced.contains(node);
            if (!obtainableItem) continue;
            obtainable++;
            String mod = item.substring(0, item.indexOf(':'));
            int[] c = coverageByMod.computeIfAbsent(mod, k -> new int[2]);
            c[0]++;
            Long u = publisher.units.get(node);
            if (u != null) {
                priced++;
                c[1]++;
                if (u < 10) lowPrecision.add(item);
            } else {
                String reason = gapReason(node);
                gaps.add(new Gap(item, reason));
                gapReasons.merge(reason.replaceAll(" \\(.*", ""), 1, Integer::sum);
            }
        }
    }

    private Map<String, Map<String, Integer>> producerTypes;

    private String gapReason(String node) {
        if (producerTypes == null) {
            producerTypes = new java.util.HashMap<>();
            for (Conversion conv : model.graph.conversions()) {
                if (conv.isChoice()) continue;
                for (Term t : conv.outputs()) producerTypes.computeIfAbsent(t.node(), k -> new TreeMap<>()).merge(conv.type(), 1, Integer::sum);
            }
        }
        Integer n = model.graph.find(node);
        if (n == null) return "no producer";
        double v = model.result.value[n];
        if (!Double.isInfinite(v) && v * publisher.precision < 1) return "below one unit (" + v + ")";
        if (!Double.isInfinite(v)) return "lowered to zero by rounding repair";
        Map<String, Integer> types = producerTypes.getOrDefault(node, Map.of());
        return "no route from priced inputs (" + types + ")";
    }

    private void exchangePaths() {
        Set<String> namespaces = Set.of("projecte", "projectexpansion", "projecteintegration", "projectex", "teamprojecte", "projectextended");
        for (String item : new java.util.TreeSet<>(model.registry.items)) {
            String ns = item.substring(0, item.indexOf(':'));
            String path = item.substring(item.indexOf(':') + 1);
            if (namespaces.contains(ns) || path.contains("condenser") || path.contains("transmutation") || path.contains("emc_")
                    || path.contains("_emc") || path.contains("collector") && ns.contains("proj") || path.contains("power_flower")) {
                exchangePaths.add(item);
            }
        }
    }

    public double coverage() {
        return obtainable == 0 ? 0 : priced / (double) obtainable;
    }

    public Map<String, Object> summary() {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("obtainable", obtainable);
        s.put("priced", priced);
        s.put("coverage", coverage());
        s.put("strictExploits", exploits.size());
        s.put("dupeCycles", model.solver.dupeReports.size());
        return s;
    }
}
