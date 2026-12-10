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
        return chain(node, depth, via(), shownValues());
    }

    /** The route the solve itself found (before the publisher's integer pass re-derived it). */
    public List<String> solvedChain(String node, int depth) {
        return chain(node, depth, model.result.via, model.result.value);
    }

    private List<String> chain(String node, int depth, int[] routes, double[] values) {
        List<String> out = new ArrayList<>();
        Integer n = model.graph.find(node);
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        while (n != null && depth-- > 0 && seen.add(n)) {
            String name = model.graph.name(n);
            int via = routes[n];
            String why;
            if (via >= 0) {
                Conversion c = model.graph.conversions().get(via);
                why = c.type() + " " + c.id();
            } else {
                String hint = model.hintSource.get(name);
                why = hint != null ? "hint: " + hint : model.pins.containsKey(name) ? "pin" : "";
            }
            out.add(name + " = " + num(values[n]) + " <- " + why);
            if (via < 0) break;
            int next = -1;
            double best = -1;
            int[] in = model.solver.inputs(via);
            for (int k = 0; k < in.length; k++) {
                double contribution = model.solver.inputAmounts(via)[k] * values[in[k]];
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
        p.printf("strict exploits %d; near misses (gain 0.999-1) %d; pack dupe cycles %d; multiplier loops %d%n", audit.exploits.size(),
                audit.nearMisses.size(), model.solver.dupeReports.size(), model.multiplierLoops.size());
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
        List<String> chained = new ArrayList<>(List.of("i:minecraft:diamond", "i:minecraft:iron_ingot", "i:minecraft:coal", "i:minecraft:glass_pane"));
        // Diagnostics: -Dauram.emc.chains=node,node adds chains to this section.
        String extra = System.getProperty("auram.emc.chains");
        if (extra != null) for (String node : extra.split(",")) if (!node.isBlank()) chained.add(node.trim());
        for (String item : chained) {
            for (String line : chain(item, 8)) p.println("  " + line);
            List<String> solved = solvedChain(item, 8);
            if (!solved.isEmpty() && !solved.get(0).equals(chain(item, 1).get(0))) {
                p.println("  solved route:");
                for (String line : solved) p.println("    " + line);
            }
            p.println();
        }
        sanity(p, diamond);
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
        p.println("Free generators (cut: machines making items from energy alone for over 1/0.85 of the energy's worth)");
        p.println("---------------------------------------------------------------------------------------------------");
        for (String d : model.freeGenerators) p.println("  " + d);
        if (model.freeGenerators.isEmpty()) p.println("  none");
        p.println();
        p.println("Multiplier loops (cut: an item's cheapest route consumed the item itself; free generation in the pack)");
        p.println("-------------------------------------------------------------------------------------------------");
        for (String d : model.multiplierLoops) p.println("  " + d);
        if (model.multiplierLoops.isEmpty()) p.println("  none");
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

    /** Published value of an item, or the solved one when it was not published. */
    private double shown(String node) {
        return publisher.units.containsKey(node) ? publisher.published(node) : model.value(node);
    }

    /** Ore products priced this many times under what their ore's gathering value gives are listed with their chain. */
    static final double UNDERCUT = 10;

    /**
     * Checks a player would do by hand: is surface dirt priced like stone, how many diamonds does a stack of the
     * dearest bulk surface block buy, and which ore products are priced far under their ore, by what route.
     */
    /** What a player banks for a block: its item's published value, else the census hint for the block itself. */
    private Double gathered(String block) {
        String item = model.registry.blockItems.get(block);
        if (item != null && publisher.units.containsKey("i:" + item)) return publisher.published("i:" + item);
        return model.hints.get("b:" + block);
    }

    private void sanity(PrintWriter p, double diamond) {
        p.println("Sanity checks");
        p.println("-------------");
        p.println("  Surface blocks vs the dimension's main stone, as published items (top 5 by surface cover; '!' over 2x):");
        record Bulk(String dim, String block, String item, double perChunk, double stack) {
        }
        List<Bulk> bulk = new ArrayList<>();
        for (Map.Entry<String, CensusData.Dimension> e : model.census.worldgen.entrySet()) {
            String dim = e.getKey();
            CensusData.Dimension d = e.getValue();
            Object summary = model.facts.get("dimensions") instanceof Map<?, ?> m ? m.get(dim) : null;
            if (!(summary instanceof Map<?, ?> sm) || sm.containsKey("skipped") || sm.get("reference") == null || d.surface().isEmpty()) continue;
            String reference = (String) sm.get("reference");
            Double ref = gathered(reference);
            if (ref == null || ref <= 0) continue;
            StringBuilder line = new StringBuilder();
            d.surface().entrySet().stream().sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).limit(5).forEach(t -> {
                Double v = gathered(t.getKey());
                if (v == null) return;
                line.append(String.format(" %s %.2gx%s", t.getKey(), v / ref, v / ref > 2 ? "!" : ""));
            });
            p.printf("    %-34s %s = %s:%s%n", dim, reference, num(ref), line);
            for (Map.Entry<String, Long> t : d.surface().entrySet()) {
                double perChunk = t.getValue() / (double) d.chunks();
                String item = model.registry.blockItems.get(t.getKey());
                if (perChunk < 64 || item == null || !publisher.units.containsKey("i:" + item)) continue;
                bulk.add(new Bulk(dim, t.getKey(), item, perChunk, 64 * shown("i:" + item)));
            }
        }
        p.println("  A stack of the dearest bulk surface blocks (64+ on top per chunk), in diamonds:");
        bulk.stream().sorted((a, b) -> Double.compare(b.stack(), a.stack())).limit(10).forEach(b ->
                p.printf("    64 x %-40s = %10s EMC = %8.4f diamonds  (%s, %.0f per chunk on top)%n", b.item(), num(b.stack()),
                        diamond > 0 ? b.stack() / diamond : Double.NaN, b.dim(), b.perChunk()));
        if (bulk.isEmpty()) p.println("    no surface counts in the census");
        // Ore products: an ore block (named *_ore_*) the census prices at 50x stone or more, and each item its non-silk
        // tool drops. The ore's gathering value per item is what a player pays by hand; far under it means another
        // route (a machine, a mob, a guess) sets the price, and the chain shows which.
        p.printf("  Ore products priced under 1/%s of their ore's gathering value:%n", num(UNDERCUT));
        record Undercut(String item, String block, double fromOre, double value) {
        }
        Map<String, Undercut> worst = new LinkedHashMap<>();
        for (CensusData.BlockDrops block : model.census.blocks) {
            Double ore = model.hints.get("b:" + block.block());
            if (ore == null) continue;
            String why = model.hintSource.getOrDefault("b:" + block.block(), "");
            String path = block.block().substring(block.block().indexOf(':') + 1);
            if (why.contains("surface") || !why.startsWith("census") || !java.util.Arrays.asList(path.split("_")).contains("ore")) continue;
            double stone = model.config.baseUnit;
            if (ore < 50 * stone) continue;
            for (CensusData.Variant variant : block.variants()) {
                if (variant.tool().endsWith("+silk")) continue;
                for (Map.Entry<String, Double> drop : variant.drops().entrySet()) {
                    String item = "i:" + drop.getKey();
                    if (drop.getValue() <= 0 || drop.getKey().equals(block.item()) || !publisher.units.containsKey(item)) continue;
                    double fromOre = ore / drop.getValue();
                    double value = shown(item);
                    Undercut u = worst.get(item);
                    if (value * UNDERCUT < fromOre && (u == null || fromOre > u.fromOre())) worst.put(item, new Undercut(item, block.block(), fromOre, value));
                }
            }
        }
        List<Undercut> undercuts = new ArrayList<>(worst.values());
        undercuts.sort((a, b) -> Double.compare(b.fromOre() / b.value(), a.fromOre() / a.value()));
        p.printf("    %d items%n", undercuts.size());
        for (Undercut u : undercuts.subList(0, Math.min(25, undercuts.size()))) {
            p.printf("    %-40s %10s, ore %s gives %s each (%.0fx)%n", u.item().substring(2), num(u.value()), u.block(), num(u.fromOre()), u.fromOre() / u.value());
            List<String> chain = chain(u.item(), 6);
            for (int i = 0; i < chain.size(); i++) p.println("        " + (i == 0 ? "" : "<- ") + chain.get(i));
        }
        p.println();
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
