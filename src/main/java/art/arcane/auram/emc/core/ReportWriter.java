package art.arcane.auram.emc.core;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Writes the economy report (txt and HTML) and the values snapshot with each value's provenance. */
public final class ReportWriter {
    public static final List<String> REFERENCE_ITEMS = List.of("i:minecraft:stone", "i:minecraft:cobblestone", "i:minecraft:dirt",
            "i:minecraft:oak_log", "i:minecraft:coal", "i:minecraft:iron_ingot", "i:minecraft:gold_ingot", "i:minecraft:redstone",
            "i:minecraft:lapis_lazuli", "i:minecraft:diamond", "i:minecraft:emerald", "i:minecraft:netherite_ingot",
            "i:minecraft:glass", "i:minecraft:glass_pane", "i:minecraft:ender_pearl", "i:minecraft:nether_star", "i:minecraft:elytra");

    private final EconomyModel model;
    private final Publisher publisher;
    private final Audit audit;
    private final EnchantPricing enchants;
    public final Map<String, String> lines = new LinkedHashMap<>();

    public ReportWriter(EconomyModel model, Publisher publisher, Audit audit, EnchantPricing enchants) {
        this.model = model;
        this.publisher = publisher;
        this.audit = audit;
        this.enchants = enchants;
    }

    public String provenance(String node) {
        Integer n = model.graph.find(node);
        if (n == null) return "";
        int via = via()[n];
        if (via >= 0) {
            Conversion c = model.graph.conversions().get(via);
            return c.type() + " " + c.id();
        }
        String hint = model.hintSource.get(node);
        return hint != null ? "hint: " + hint : model.pins.containsKey(node) ? "pin" : "";
    }

    /** Routes and values as published: the integer pass, or the solve when nothing was published yet. */
    private int[] shownVia;

    private int[] via() {
        if (publisher.passVia == null) return model.result.via;
        if (shownVia == null) {
            // Where the integer pass kept the solved value as given, the solve's route explains it.
            shownVia = publisher.passVia.clone();
            for (int n = 0; n < shownVia.length; n++) if (shownVia[n] < 0) shownVia[n] = model.result.via[n];
        }
        return shownVia;
    }

    private double[] shownValues() {
        return publisher.passValues != null ? publisher.passValues : model.result.value;
    }

    /** Follows the conversions that priced a node back to its gathering hints. */
    public List<String> chain(String node, int depth) {
        List<String> out = new ArrayList<>();
        Integer n = model.graph.find(node);
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        while (n != null && depth-- > 0 && seen.add(n)) {
            out.add(model.graph.name(n) + " = " + num(shownValues()[n]) + " <- " + provenance(model.graph.name(n)));
            int via = via()[n];
            if (via < 0) break;
            int next = -1;
            double best = -1;
            int[] in = model.solver.inputs(via);
            for (int k = 0; k < in.length; k++) {
                double contribution = model.solver.inputAmounts(via)[k] * shownValues()[in[k]];
                if (contribution > best) {
                    best = contribution;
                    next = in[k];
                }
            }
            n = next < 0 ? null : next;
        }
        return out;
    }

    public String text() {
        StringWriter sw = new StringWriter();
        PrintWriter p = new PrintWriter(sw);
        double diamond = publisher.units.containsKey("i:minecraft:diamond") ? publisher.published("i:minecraft:diamond") : model.value("i:minecraft:diamond");
        p.println("Auram EMC economy report");
        p.println("========================");
        p.printf("solve %d ms; graph %d nodes, %d conversions; repair rounds %d (%d lowered)%n", model.solveMillis, model.graph.size(),
                model.graph.conversions().size(), publisher.rounds, publisher.lowered);
        p.printf("precision %d units per EMC; published %d items%n", publisher.precision, publisher.units.size());
        p.printf("coverage %d / %d obtainable items = %.1f%%%n", audit.priced, audit.obtainable, audit.coverage() * 100);
        p.printf("strict exploits %d; near misses (gain 0.999-1) %d; pack dupe cycles %d%n", audit.exploits.size(), audit.nearMisses.size(),
                model.solver.dupeReports.size());
        p.println();
        p.println("Reference values");
        p.println("----------------");
        for (String item : REFERENCE_ITEMS) {
            Long u = publisher.units.get(item);
            p.printf("  %-32s %14s   %s%n", item.substring(2), u == null ? "unpriced" : EmcFormat.plain(u, publisher.precision), provenance(item));
            if (publisher.loweredBy.containsKey(item)) p.printf("  %-32s %14s   solved %s, lowered by %s%n", "", "", num(model.value(item)), publisher.loweredBy.get(item));
        }
        double tick = model.value(EconomyGraph.FURNACE_TICK);
        if (model.pins.containsKey(EconomyGraph.FURNACE_TICK)) {
            p.printf("  furnace burn tick   %s EMC  (pinned: %s, x %s; energy.price %s)%n", num(tick),
                    "cheapestFuel".equals(model.config.energyPrice) ? "cheapest hand-gathered fuel per tick, " + model.energyFuel
                            : "hand-gathered " + model.energyFuel + " / 1600", num(model.config.energyAnchor), model.config.energyPrice);
            p.printf("  coal gathered       %s EMC  (hand-gathered from ore; / 1600 = %s per tick)%n", num(model.coalGathered), num(model.coalGathered / 1600));
        } else {
            p.printf("  furnace burn tick   %s EMC  (%s)%n", num(tick), provenance(EconomyGraph.FURNACE_TICK));
        }
        p.printf("  solved coal / 1600  %s EMC (coal's cheapest route, for comparison)%n", num(model.value("i:minecraft:coal") / 1600));
        p.printf("  energy farms        %d fuel burns cut (worth over %.3fx the fuel); %d within the slack%n", model.energyLoops.size(),
                EconomyModel.ENERGY_SLACK, audit.energyFarms.size());
        p.printf("  1000 FE             %s EMC  (EnderIO Stirling %s FE per burn tick)%n", num(model.value(EconomyGraph.FE) * 1000), num((Double) model.facts.get("fePerBurnTick")));
        p.printf("  coal -> FE          %s FE%n", num(1600 * (Double) model.facts.get("fePerBurnTick")));
        p.printf("  1000 mana           %s EMC  (Endoflame %s mana per burn tick)%n", num(model.value(EconomyGraph.MANA) * 1000), num((Double) model.facts.get("manaPerBurnTick")));
        p.printf("  1 source            %s EMC  (Volcanic Sourcelink %s per burn tick)%n", num(model.value(EconomyGraph.SOURCE)), num((Double) model.facts.get("sourcePerBurnTick")));
        p.printf("  1000 LP             %s EMC  (%s)%n", num(model.value(EconomyGraph.LP) * 1000), provenance(EconomyGraph.LP));
        p.printf("  1 XP                %s EMC  (%s)%n", num(model.value(EconomyGraph.XP)), provenance(EconomyGraph.XP));
        p.printf("  diamond tie ratio   v(diamond)/8192 = %s%n", num(diamond / 8192));
        if (enchants != null) p.printf("  enchanting roll     %d XP + lapis = %s EMC over %d results%n", enchants.xpPerRoll, num(enchants.rollCost), enchants.results);
        p.println();
        p.println("Value chains");
        p.println("------------");
        for (String item : List.of("i:minecraft:diamond", "i:minecraft:iron_ingot", "i:minecraft:coal", "i:minecraft:glass_pane")) {
            for (String line : chain(item, 8)) p.println("  " + line);
            p.println();
        }
        p.println("Census");
        p.println("------");
        if (!model.census.missing.isEmpty()) p.println("  missing census files: " + model.census.missing);
        Object dims = model.facts.get("dimensions");
        if (dims instanceof Map<?, ?> m) m.forEach((k, v) -> p.println("  " + k + ": " + v));
        p.println();
        p.println("Dimension tiers (hints file): " + model.config.dimensionTiers + ", default " + model.config.defaultTier);
        p.println();
        p.println("Strict exploits (must be empty)");
        p.println("-------------------------------");
        for (Audit.Finding f : audit.exploits) p.printf("  gain %.6f  %s [%s] cost %s made %s  %s%n", f.gain(), f.id(), f.type(), num(f.cost()), num(f.made()), f.detail());
        if (audit.exploits.isEmpty()) p.println("  none");
        p.println();
        p.println("Energy farms (fuel burns cut: the fuel burns into more than 1/0.85 of its value at the tick price)");
        p.println("------------------------------------------------------------------------------------------------");
        for (String d : model.energyLoops) p.println("  " + d);
        if (model.energyLoops.isEmpty()) p.println("  none");
        p.println();
        p.println("Pack dupe cycles (excluded from pricing; fix in the pack)");
        p.println("---------------------------------------------------------");
        for (String d : model.solver.dupeReports) p.println("  " + d);
        if (model.solver.dupeReports.isEmpty()) p.println("  none");
        p.println();
        p.println("Coverage gaps by reason");
        p.println("-----------------------");
        audit.gapReasons.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).forEach(e -> p.printf("  %6d  %s%n", e.getValue(), e.getKey()));
        p.println();
        p.println("Coverage by mod (worst 40 by missing count)");
        p.println("-------------------------------------------");
        audit.coverageByMod.entrySet().stream().sorted((a, b) -> (b.getValue()[0] - b.getValue()[1]) - (a.getValue()[0] - a.getValue()[1])).limit(40)
                .forEach(e -> p.printf("  %-28s %5d / %5d  (%d missing)%n", e.getKey(), e.getValue()[1], e.getValue()[0], e.getValue()[0] - e.getValue()[1]));
        p.println();
        p.println("Recipe extraction by type (most skipped first, top 60)");
        p.println("------------------------------------------------------");
        model.reader.stats.entrySet().stream().sorted((a, b) -> b.getValue().skipped - a.getValue().skipped).limit(60)
                .forEach(e -> p.printf("  %-48s n=%5d json=%5d generic=%5d skipped=%5d %s%n", e.getKey(), e.getValue().recipes, e.getValue().json,
                        e.getValue().generic, e.getValue().skipped, e.getValue().reasons));
        p.println();
        p.println("EMC exchange paths in the pack (only condensers are supported; ban the rest)");
        p.println("---------------------------------------------------------------------------");
        for (String e : audit.exchangePaths) p.println("  " + e);
        p.println();
        p.printf("Exchange recipes kept out of pricing (hints.json exchangeRecipes): %d%n", model.exchangeRecipes.size());
        for (String e : model.exchangeRecipes) p.println("  " + e);
        p.println();
        p.printf("Items under 10 units of precision: %d%n", audit.lowPrecision.size());
        if (!model.notes.isEmpty()) {
            p.println();
            p.println("Notes");
            for (String n : model.notes) p.println("  " + n);
        }
        p.println();
        p.println("Inferred downward: " + model.inferred.size());
        model.inferred.entrySet().stream().limit(50).forEach(e -> p.println("  " + e.getKey() + " <- " + e.getValue()));
        p.flush();
        return sw.toString();
    }

    public String html(String text) {
        String escaped = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<!doctype html><html><head><meta charset=\"utf-8\"><title>Auram EMC report</title><style>"
                + ":root{--bg:#fff;--fg:#1d1d1f}@media (prefers-color-scheme:dark){:root{--bg:#161618;--fg:#e8e8ea}}"
                + "body{background:var(--bg);color:var(--fg);font:13px/1.45 ui-monospace,Menlo,monospace;margin:16px}pre{white-space:pre-wrap}"
                + "</style></head><body><pre>" + escaped + "</pre></body></html>";
    }

    public String values() {
        StringBuilder out = new StringBuilder("item\tunits\temc\tsource\n");
        publisher.units.forEach((node, u) -> out.append(node.substring(2)).append('\t').append(u).append('\t')
                .append(EmcFormat.plain(u, publisher.precision)).append('\t').append(provenance(node)).append('\n'));
        return out.toString();
    }

    public void write(Path dir) throws IOException {
        Files.createDirectories(dir);
        String text = text();
        Files.writeString(dir.resolve("report.txt"), text, StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("report.html"), html(text), StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("values.tsv"), values(), StandardCharsets.UTF_8);
        StringBuilder gaps = new StringBuilder("item\treason\n");
        for (Audit.Gap g : audit.gaps) gaps.append(g.item()).append('\t').append(g.reason()).append('\n');
        Files.writeString(dir.resolve("gaps.tsv"), gaps.toString(), StandardCharsets.UTF_8);
        StringBuilder near = new StringBuilder("gain\tid\ttype\tcost\tmade\n");
        for (Audit.Finding f : audit.nearMisses) near.append(f.gain()).append('\t').append(f.id()).append('\t').append(f.type()).append('\t').append(f.cost()).append('\t').append(f.made()).append('\n');
        Files.writeString(dir.resolve("tight-recipes.tsv"), near.toString(), StandardCharsets.UTF_8);
    }

    static String num(double d) {
        if (Double.isInfinite(d)) return "unpriced";
        if (Double.isNaN(d)) return "n/a";
        return String.format("%.6g", d);
    }
}
