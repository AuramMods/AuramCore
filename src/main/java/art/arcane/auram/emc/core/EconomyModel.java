package art.arcane.auram.emc.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Builds the full economy graph (recipes plus every implicit conversion), derives gathering hints from the
 * census, and solves it. Pure Java: the in-game path and the offline tools feed it the same records.
 *
 * <p>Implicit node kinds added here: {@code b:<block>} a block in the world, {@code m:<entity>} one kill,
 * {@code loot:<table>} one opened chest.</p>
 */
public final class EconomyModel {
    public final EconomyGraph graph = new EconomyGraph();
    public final RegistryIndex registry;
    public final CensusData census;
    public final HintConfig config;
    public final RecipeReader reader;
    /** upper bounds by node, with the reason each was set */
    public final Map<String, Double> hints = new HashMap<>();
    public final Map<String, String> hintSource = new HashMap<>();
    /** Hints that are estimates rather than measurements (mob danger, boss shares, chest effort): phase 2 only. */
    public final Set<String> guessed = new HashSet<>();
    public final Map<String, Double> pins = new LinkedHashMap<>();
    /** values found by downward inference, with the conversion that bounded them */
    public final Map<String, String> inferred = new LinkedHashMap<>();
    public final Map<String, Object> facts = new LinkedHashMap<>();
    public final List<String> notes = new ArrayList<>();

    public EconomySolver solver;
    public EconomySolver.Result result;
    public long solveMillis;

    public EconomyModel(RegistryIndex registry, CensusData census, HintConfig config, RecipeSchemas schemas) {
        this.registry = registry;
        this.census = census;
        this.config = config;
        this.reader = new RecipeReader(graph, registry, schemas);
        this.reader.machineTime(config.machineTicks, config::manual);
    }

    public void addRecipe(RecipeRecord record) {
        reader.read(record);
    }

    /** Adds every conversion that does not come from RecipeManager. Call after all recipes are read. */
    public void addImplicit() {
        addEnergy();
        addFuels();
        addFoods();
        addBuckets();
        addBlocks();
        addTransmutations();
        addMobs();
        addChests();
        config.pins.forEach(pins::put);
    }

    // ---- energy --------------------------------------------------------------------------------------------------

    private void addEnergy() {
        var e = config.energy;
        var stirling = census.energy.has("enderio_stirling") ? census.energy.getAsJsonObject("enderio_stirling") : e.getAsJsonObject("enderioStirling");
        double generation = HintConfig.num(stirling, "generation", 40);
        double burnSpeed = HintConfig.num(stirling, "burnSpeed", 0.375);
        double efficiency = HintConfig.num(stirling, "fuelEfficiencyBase", 80);
        // EnderIO Stirling (StirlingGeneratorBlockEntity.igniteFuel): a fuel's furnace ticks burn for
        // furnaceTicks × burnSpeed × efficiency generator ticks, each adding generation FE.
        double fePerBurnTick = generation * burnSpeed * (efficiency / 100.0);
        double mana = HintConfig.num(e, "endoflameManaPerBurnTick", 1.5);
        double source = HintConfig.num(e, "volcanicSourcePerBurnTick", 1 / 12.0);
        facts.put("fePerBurnTick", fePerBurnTick);
        facts.put("manaPerBurnTick", mana);
        facts.put("sourcePerBurnTick", source);
        energy("energy:stirling", EconomyGraph.FE, fePerBurnTick);
        energy("energy:endoflame", EconomyGraph.MANA, mana);
        energy("energy:volcanic_sourcelink", EconomyGraph.SOURCE, source);
    }

    private void energy(String id, String node, double perBurnTick) {
        graph.add(new Conversion(id, "energy", List.of(new Term(EconomyGraph.FURNACE_TICK, 1)), List.of(new Term(node, perBurnTick)), Conversion.Kind.ENERGY));
    }

    private void addFuels() {
        for (Map.Entry<String, Integer> fuel : registry.burnTicks.entrySet()) {
            if (fuel.getValue() <= 0) continue;
            String item = fuel.getKey();
            List<Term> outputs = new ArrayList<>();
            outputs.add(new Term(EconomyGraph.FURNACE_TICK, fuel.getValue()));
            String remainder = registry.remainders.get(item);
            if (remainder != null) outputs.add(new Term("i:" + remainder, 1));
            graph.add(new Conversion("fuel:" + item, "fuel", List.of(new Term("i:" + item, 1)), outputs, Conversion.Kind.ENERGY));
        }
    }

    private void addFoods() {
        double foodPerHealth = HintConfig.num(config.energy, "foodPointsPerHealth", 1.5);
        double lpPerHealth = HintConfig.num(config.energy, "lpPerHealth", 100);
        for (Map.Entry<String, double[]> food : census.foods.entrySet()) {
            double nutrition = food.getValue()[0];
            if (nutrition <= 0 || !registry.items.contains(food.getKey())) continue;
            List<Term> outputs = new ArrayList<>();
            outputs.add(new Term(EconomyGraph.LP, nutrition / foodPerHealth * lpPerHealth));
            String remainder = registry.remainders.get(food.getKey());
            if (remainder != null) outputs.add(new Term("i:" + remainder, 1));
            graph.add(new Conversion("food:" + food.getKey(), "food", List.of(new Term("i:" + food.getKey(), 1)), outputs, Conversion.Kind.ENERGY));
        }
    }

    // ---- containers ----------------------------------------------------------------------------------------------

    private void addBuckets() {
        for (Map.Entry<String, String> bucket : registry.bucketFluids.entrySet()) {
            String item = "i:" + bucket.getKey();
            String fluid = "f:" + bucket.getValue();
            if (item.equals("i:minecraft:bucket")) continue;
            graph.add(new Conversion("bucket_fill:" + bucket.getKey(), "bucket",
                    List.of(new Term("i:minecraft:bucket", 1), new Term(fluid, 1000)), List.of(new Term(item, 1)), Conversion.Kind.RECIPE));
            graph.add(new Conversion("bucket_empty:" + bucket.getKey(), "bucket",
                    List.of(new Term(item, 1)), List.of(new Term("i:minecraft:bucket", 1), new Term(fluid, 1000)), Conversion.Kind.RECIPE));
        }
    }

    // ---- blocks --------------------------------------------------------------------------------------------------

    private void addBlocks() {
        Set<String> renewable = new HashSet<>();
        for (String tag : config.renewableBlockTags) renewable.addAll(registry.blockTags.getOrDefault(tag, List.of()));
        Map<String, Object> dims = new TreeMap<>();
        for (Map.Entry<String, CensusData.Dimension> dim : census.worldgen.entrySet()) {
            String name = dim.getKey();
            CensusData.Dimension d = dim.getValue();
            if (config.ignoredDimensions.contains(name) || d.chunks() <= 0) continue;
            String reference = null;
            long refCount = 0;
            for (Map.Entry<String, Long> c : d.counts().entrySet()) {
                if (config.fillerBlocks.contains(c.getKey())) continue;
                if (c.getValue() > refCount) {
                    refCount = c.getValue();
                    reference = c.getKey();
                }
            }
            double tier = config.tier(name);
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("chunks", d.chunks());
            summary.put("blocks", d.counts().size());
            summary.put("reference", reference);
            summary.put("referencePerChunk", d.chunks() == 0 ? 0 : refCount / (double) d.chunks());
            summary.put("tier", tier);
            if (reference == null || refCount / (double) d.chunks() < config.minimumSolidPerChunk) {
                summary.put("skipped", "fewer than " + config.minimumSolidPerChunk + " reference blocks per chunk");
                dims.put(name, summary);
                continue;
            }
            dims.put(name, summary);
            summary.put("surfaceBlocks", d.surface().size());
            if (d.surface().isEmpty()) notes.add("census " + name + " has no surface counts; its blocks are priced by volume share only");
            int surfaced = 0;
            for (Map.Entry<String, Long> c : d.counts().entrySet()) {
                String block = c.getKey();
                // Two ways to gather a block; it is worth the cheaper. Underground, by volume share: a block 1,000x
                // rarer than the dimension's main stone takes about 1,000 digs to find. On the surface: lying on top of
                // the open ground (a desert's sand, a dimension's top soil), finding it costs a scan of the columns
                // it covers, so a block on every column is as cheap as the stone.
                double rarity = refCount / (double) c.getValue();
                double cost = rarity;
                long top = d.surface().getOrDefault(block, 0L);
                String route = String.format("%d of %d %s", c.getValue(), refCount, reference);
                if (top > 0 && top >= config.surfaceShare * c.getValue()) {
                    double perChunk = top / (double) d.chunks();
                    double surface = 1 + config.surfaceScan * 256 / perChunk;
                    if (surface < cost) {
                        cost = surface;
                        route = String.format("surface %.3g per chunk (%d%% of it on top), volume share %s x", perChunk,
                                Math.round(100.0 * top / c.getValue()), fmt(rarity));
                        surfaced++;
                    }
                }
                double value = config.baseUnit * cost * tier;
                String why = String.format("census %s: %s, tier %s", name, route, fmt(tier));
                if (renewable.contains(block)) {
                    value *= config.renewableFactor;
                    why += ", renewable x" + fmt(config.renewableFactor);
                }
                hint("b:" + block, value, why);
                if (registry.fluids.contains(block)) {
                    graph.add(new Conversion("fluid_source:" + block, "fluid_source", List.of(new Term("b:" + block, 1)),
                            List.of(new Term("f:" + block, 1000)), Conversion.Kind.DROP));
                }
            }
            summary.put("pricedFromSurface", surfaced);
        }
        facts.put("dimensions", dims);
        Map<String, String> itemByBlock = registry.blockItems;
        for (CensusData.BlockDrops block : census.blocks) {
            String b = "b:" + block.block();
            String item = itemByBlock.get(block.block());
            if (item != null && registry.items.contains(item)) {
                graph.add(new Conversion("place:" + item, "place", List.of(new Term("i:" + item, 1)), List.of(new Term(b, 1)), Conversion.Kind.RECIPE));
            }
            for (CensusData.Variant variant : block.variants()) {
                List<Term> outputs = drops(variant.drops());
                if (outputs.isEmpty()) continue;
                graph.add(new Conversion("drop:" + block.block() + "@" + variant.tool(), "block_drop", List.of(new Term(b, 1)), outputs, Conversion.Kind.DROP));
            }
        }
    }

    private void addTransmutations() {
        for (String[] t : census.transmutations) {
            for (int k = 1; k < 3; k++) {
                if (t[k] == null || t[k].equals(t[0])) continue;
                graph.add(new Conversion("transmute:" + t[0] + ">" + t[k], "projecte:world_transmutation",
                        List.of(new Term("b:" + t[0], 1)), List.of(new Term("b:" + t[k], 1)), Conversion.Kind.RECIPE));
            }
        }
    }

    // ---- mobs and loot -------------------------------------------------------------------------------------------

    private void addMobs() {
        var m = config.mobs;
        double unit = HintConfig.num(m, "unit", 0.5);
        String refId = m.has("referenceEntity") ? m.get("referenceEntity").getAsString() : "minecraft:zombie";
        String refDim = m.has("referenceDimension") ? m.get("referenceDimension").getAsString() : "minecraft:overworld";
        double noSpawn = HintConfig.num(m, "noSpawnRarity", 5);
        double bossHealth = HintConfig.num(m, "bossHealth", 150);
        double bossFactor = HintConfig.num(m, "bossFactor", 10);
        double maxRarity = HintConfig.num(m, "maxRarity", 50);
        CensusData.Mob ref = null;
        for (CensusData.Mob mob : census.mobs) if (mob.id().equals(refId)) ref = mob;
        if (ref == null) {
            notes.add("mob reference " + refId + " missing from census; mob drops unpriced");
            return;
        }
        double refDanger = danger(ref);
        double refShare = ref.spawnShare().getOrDefault(refDim, 0.0);
        if (refShare <= 0) refShare = 0.05;
        Map<String, Double> mobValues = new HashMap<>();
        for (CensusData.Mob mob : census.mobs) {
            if (mob.health() <= 0) continue;
            double danger = danger(mob) / refDanger;
            double best = Double.POSITIVE_INFINITY;
            String why = null;
            for (Map.Entry<String, Double> spawn : mob.spawnShare().entrySet()) {
                if (spawn.getValue() <= 0 || config.ignoredDimensions.contains(spawn.getKey())) continue;
                double rarity = Math.min(maxRarity, refShare / spawn.getValue());
                double v = unit * danger * rarity * config.tier(spawn.getKey());
                if (v < best) {
                    best = v;
                    why = String.format("mob danger %.2f x rarity %.2f x tier %s in %s", danger, rarity, fmt(config.tier(spawn.getKey())), spawn.getKey());
                }
            }
            if (Double.isInfinite(best)) {
                best = unit * danger * noSpawnRarity(noSpawn, maxRarity) * config.defaultTier;
                why = String.format("mob danger %.2f, no natural spawn (rarity %s, tier %s)", danger, fmt(noSpawn), fmt(config.defaultTier));
            }
            if (mob.health() >= bossHealth) {
                best *= bossFactor;
                why += ", boss x" + fmt(bossFactor);
            }
            String node = "m:" + mob.id();
            hint(node, best, why);
            guessed.add(node);
            mobValues.put(mob.id(), best);
            if (mob.drops() != null) {
                List<Term> outputs = drops(mob.drops());
                if (!outputs.isEmpty()) graph.add(new Conversion("kill:" + mob.id(), "mob_drop", List.of(new Term(node, 1)), outputs, Conversion.Kind.LOOT));
            }
        }
        for (var boss : config.bossItems.entrySet()) {
            var o = boss.getValue().getAsJsonObject();
            String entity = o.get("boss").getAsString();
            Double v = mobValues.get(entity);
            if (v == null) continue;
            double share = HintConfig.num(o, "share", 1);
            hint("i:" + boss.getKey(), v * share, "boss item: " + fmt(share) + " of a " + entity + " kill");
            guessed.add("i:" + boss.getKey());
        }
    }

    private static double noSpawnRarity(double noSpawn, double max) {
        return Math.min(noSpawn, max);
    }

    private static double danger(CensusData.Mob mob) {
        return mob.health() * Math.max(1, mob.attack()) * (1 + mob.armor() / 20.0);
    }

    private void addChests() {
        double unit = HintConfig.num(config.chests, "unit", 2.0);
        for (CensusData.Chest chest : census.chests) {
            List<Term> outputs = drops(chest.items());
            if (outputs.isEmpty()) continue;
            String node = "loot:" + chest.table();
            hint(node, unit, "one opened chest (" + fmt(unit) + ")");
            guessed.add(node);
            graph.add(new Conversion("chest:" + chest.table(), "chest_loot", List.of(new Term(node, 1)), outputs, Conversion.Kind.LOOT));
        }
    }

    private List<Term> drops(Map<String, Double> drops) {
        List<Term> outputs = new ArrayList<>();
        for (Map.Entry<String, Double> d : drops.entrySet()) {
            String id = d.getKey();
            if (id.endsWith("{nbt}") || !registry.items.contains(id) || d.getValue() <= 0) continue;
            outputs.add(new Term("i:" + id, d.getValue()));
        }
        return outputs;
    }

    private void hint(String node, double value, String why) {
        Double old = hints.get(node);
        if (old != null && old <= value) return;
        hints.put(node, value);
        hintSource.put(node, why);
    }

    // ---- solve ---------------------------------------------------------------------------------------------------

    /**
     * Solves to a fixpoint, then runs downward inference for items no route prices and re-solves with the
     * inferred bounds, until nothing new is priced.
     */
    /** Recipes {@link HintConfig#exchangeRecipes} kept out of pricing. */
    public final List<String> exchangeRecipes = new ArrayList<>();

    /** Coal's gathering value per item (best non-silk drop of its ore, from rarity), or NaN without census. */
    public double coalGathered = Double.NaN;

    /**
     * Time and power have a price: one furnace burn tick is pinned to the cheapest fuel per tick a player gathers by
     * hand (energy.price = cheapestFuel, the default), or to hand-gathered coal / 1600 (gatheredCoal). A price taken
     * from the full solve would follow tree farms, free generators and infinite veins down to nothing and make every
     * machine free; a coal price above the cheapest fuel lets that fuel run any machine at a gain.
     */
    private void anchorEnergy() {
        if (!"gatheredCoal".equals(config.energyPrice) && !"cheapestFuel".equals(config.energyPrice)) {
            notes.add("energy: a burn tick is priced by the solver as the cheapest fuel per tick (energy.price = " + config.energyPrice + ")");
            return;
        }
        // Coal as a player gathers it by hand: block drops, placing, buckets and hand crafting only (Auram's ores drop
        // rocks that are crafted into coal). Machines, fuels, loot and transmutation are left out.
        Integer coalNode = graph.find("i:" + HintConfig.str(config.energy, "fuelItem", "minecraft:coal"));
        if (coalNode == null) {
            notes.add("energy anchor: no coal item; energy priced by the cheapest fuel");
            return;
        }
        for (String name : hints.keySet()) graph.node(name);
        for (String name : pins.keySet()) graph.node(name);
        EconomySolver hand = new EconomySolver(graph);
        for (Conversion conv : graph.conversions()) {
            boolean byHand = conv.kind() == Conversion.Kind.DROP || conv.isChoice()
                    || conv.type().startsWith("minecraft:crafting") || conv.type().equals("crafting_shaped")
                    || conv.type().equals("crafting_shapeless") || conv.type().equals("place") || conv.type().equals("bucket");
            if (!byHand) hand.excluded.add(conv.id());
        }
        Map<String, Double> handPins = new HashMap<>(pins);
        handPins.remove(EconomyGraph.FURNACE_TICK);
        double[] byHand = hand.solve(new HashMap<>(hints), handPins).value;
        double coal = byHand[coalNode];
        if (!Double.isInfinite(coal) && coal > 0) coalGathered = coal;
        if ("cheapestFuel".equals(config.energyPrice)) {
            // The cheapest fuel per burn tick a player gathers by hand. Any machine or farm that makes fuel cheaper
            // than this turns time into value; those burns are cut as energy farms after the solve.
            Integer tick = graph.find(EconomyGraph.FURNACE_TICK);
            double best = Double.POSITIVE_INFINITY;
            List<Conversion> conversions = graph.conversions();
            for (int c = 0; tick != null && c < conversions.size(); c++) {
                Conversion conv = conversions.get(c);
                if (!conv.id().startsWith("fuel:")) continue;
                double[] burn = burn(hand, c, byHand, tick);
                if (burn == null || burn[0] <= 0) continue;
                double perTick = (burn[0] - burn[2]) / burn[1];
                if (perTick > 0 && perTick < best) {
                    best = perTick;
                    energyFuel = conv.id().substring(5);
                }
            }
            if (Double.isInfinite(best)) {
                notes.add("energy anchor: no fuel has a hand-gathered route in the census; energy priced by the solver");
                return;
            }
            pins.put(EconomyGraph.FURNACE_TICK, best * config.energyAnchor);
            return;
        }
        if (Double.isNaN(coalGathered)) {
            notes.add("energy anchor: coal has no hand-gathered route in the census; energy priced by the solver");
            return;
        }
        energyFuel = graph.name(coalNode).substring(2);
        pins.put(EconomyGraph.FURNACE_TICK, coal / 1600 * config.energyAnchor);
    }

    /** The condenser's slack: a fuel may burn into up to 1 / 0.85 of its value before it counts as an energy farm. */
    public static final double ENERGY_SLACK = 1 / 0.85;

    /** Fuel burns cut as energy farms: machines or time make the fuel for less than the energy it burns into. */
    public final List<String> energyLoops = new ArrayList<>();

    /** The fuel that set the burn-tick price, and its hand-gathered value per tick. */
    public String energyFuel;

    /**
     * Cuts every fuel burn that turns into more than {@link #ENERGY_SLACK} times its value at the pinned tick price.
     * Such a fuel is made by machines or by time (tree farms, crop growth, insolators) for less than any hand-gathered
     * fuel: running energy through it is free generation, like a collector, not a price. The pinned tick never moves
     * with these cuts, so no other value changes.
     */
    public void cutEnergyFarms(double[] v) {
        Integer tickNode = graph.find(EconomyGraph.FURNACE_TICK);
        if (tickNode == null || !pins.containsKey(EconomyGraph.FURNACE_TICK)) return;
        int tick = tickNode;
        double price = pins.get(EconomyGraph.FURNACE_TICK);
        List<Conversion> conversions = graph.conversions();
        for (int c = 0; c < conversions.size(); c++) {
            Conversion conv = conversions.get(c);
            if (!energyFarm(conv) || solver.excluded.contains(conv.id())) continue;
            double[] burn = burn(c, v, tick);
            if (burn == null) continue;
            double cost = burn[0];
            double made = burn[1] * price + burn[2];
            if (made <= cost * ENERGY_SLACK) continue;
            solver.excluded.add(conv.id());
            energyLoops.add(String.format("%s: energy farm, burns into %.3gx its value (fuel route %s)", conv.id(),
                    cost > 0 ? made / cost : Double.POSITIVE_INFINITY, route(solver.inputs(c)[0], result.via)));
        }
    }

    /** {fuel value as published, burn ticks, remainder value} of a fuel burn, or null while unpriced. */
    private double[] burn(int c, double[] v, int tick) {
        return burn(solver, c, v, tick);
    }

    private double[] burn(EconomySolver solver, int c, double[] v, int tick) {
        int[] in = solver.inputs(c), out = solver.outputs(c);
        double[] inAmt = solver.inputAmounts(c), outAmt = solver.outputAmounts(c);
        double fuel = 0, ticks = 0, rest = 0;
        for (int k = 0; k < in.length; k++) {
            if (Double.isInfinite(v[in[k]])) return null;
            fuel += inAmt[k] * floor(in[k], v[in[k]]);
        }
        for (int k = 0; k < out.length; k++) {
            if (out[k] == tick) ticks += outAmt[k];
            else if (!Double.isInfinite(v[out[k]])) rest += outAmt[k] * v[out[k]];
        }
        return ticks > 0 ? new double[]{fuel, ticks, rest} : null;
    }

    /** The value an item publishes at (floored to the precision), so a fuel's break-even survives quantization. */
    private double floor(int node, double value) {
        if (!EconomyGraph.isItem(graph.name(node)) || config.precision <= 0) return value;
        double floored = Math.floor(value * config.precision + 1e-9) / config.precision;
        return floored > 0 ? floored : value;
    }

    private String route(int node, int[] via) {
        StringBuilder s = new StringBuilder();
        for (int depth = 0; depth < 4 && node >= 0 && via[node] >= 0; depth++) {
            Conversion conv = graph.conversions().get(via[node]);
            if (s.length() > 0) s.append(" <- ");
            s.append(conv.id());
            int[] in = solver.inputs(via[node]);
            node = in.length == 0 ? -1 : in[0];
        }
        return s.length() == 0 ? "gathered" : s.toString();
    }

    private static final int MULTIPLIER_ROUNDS = 12;

    /** Machine recipes that make items from energy (or free fluids) alone: priced in phase 2, like loot. */
    private final Set<String> generators = new HashSet<>();

    /** Generators cut because they make more than {@link #ENERGY_SLACK} times their energy's worth: free generation. */
    public final List<String> freeGenerators = new ArrayList<>();

    /**
     * A recipe of a {@link HintConfig#generatorTypes} type (drilling an infinite ore vein, a void miner, a spawner), or
     * one whose every input is energy or a free fluid and which makes items (a cobblestone or ice generator). Like a collector it turns time into items, so it must not set the price of an
     * item a player gathers; it prices only what nothing measured reaches.
     */
    private boolean generator(Conversion conv) {
        if (conv.kind() != Conversion.Kind.RECIPE || conv.isChoice()) return false;
        if (config.generatorType(conv.type())) return true;
        boolean item = false;
        for (Term t : conv.outputs()) item |= EconomyGraph.isItem(t.node());
        if (!item) return false;
        for (Term t : conv.inputs()) {
            String node = t.node();
            boolean energy = node.startsWith("e:") && !node.equals(EconomyGraph.XP);
            boolean free = pins.containsKey(node) && pins.get(node) == 0;
            if (!energy && !free) return false;
        }
        return true;
    }

    /** Cuts generators that make more than {@link #ENERGY_SLACK} times the energy they use, and lists them. */
    public void cutGenerators(double[] v) {
        List<Conversion> conversions = graph.conversions();
        for (int c = 0; c < conversions.size(); c++) {
            Conversion conv = conversions.get(c);
            if (!generators.contains(conv.id()) || solver.excluded.contains(conv.id())) continue;
            double cost = 0, made = 0;
            int[] in = solver.inputs(c), out = solver.outputs(c);
            boolean priced = true;
            for (int k = 0; k < in.length; k++) {
                if (Double.isInfinite(v[in[k]])) priced = false;
                else cost += solver.inputAmounts(c)[k] * v[in[k]];
            }
            if (!priced) continue;
            for (int k = 0; k < out.length; k++) if (!Double.isInfinite(v[out[k]])) made += solver.outputAmounts(c)[k] * v[out[k]];
            if (made <= cost * ENERGY_SLACK) continue;
            solver.excluded.add(conv.id());
            freeGenerators.add(String.format("%s [%s]: makes %.3gx the energy it uses", conv.id(), conv.type(), cost > 0 ? made / cost : Double.POSITIVE_INFINITY));
        }
    }

    /** Recipe loops cut because an item's cheapest route consumed the item itself, with the loop that did it. */
    public final List<String> multiplierLoops = new ArrayList<>();

    private static final Set<String> STRUCTURAL = Set.of("place", "bucket", "fluid_source", "projecte:world_transmutation");

    /** Conversion types cut first in a multiplier loop: taking an item apart is where such loops make their extra. */
    private static final java.util.regex.Pattern DISASSEMBLY = java.util.regex.Pattern.compile(
            "melting|recycl|salvag|crush|disassembl|scrap|pulveriz|grind|smash|sag_mill|macerat|milling|dissolv|deconstruct|uncraft");

    /**
     * Finds strongly connected groups in the route graph (each priced node points at the inputs of the conversion that
     * priced it). A group whose value also flows in from outside is a multiplier: it makes more of its items than it
     * consumes. One conversion per group is cut, a disassembly step if there is one. Returns how many were cut.
     */
    private int cutMultipliers(EconomySolver.Result r) {
        int n = graph.size();
        double[] v = r.value;
        int[] via = r.via;
        List<Conversion> conversions = graph.conversions();
        // Tarjan, iterative.
        int[] index = new int[n], low = new int[n], comp = new int[n];
        java.util.Arrays.fill(index, -1);
        boolean[] onStack = new boolean[n];
        int[] stack = new int[n];
        int sp = 0, counter = 0, comps = 0;
        int[] callNode = new int[n], callEdge = new int[n];
        for (int root = 0; root < n; root++) {
            if (index[root] >= 0) continue;
            int depth = 0;
            callNode[0] = root;
            callEdge[0] = 0;
            index[root] = low[root] = counter++;
            stack[sp++] = root;
            onStack[root] = true;
            while (depth >= 0) {
                int node = callNode[depth];
                int[] edges = routeInputs(node, v, via);
                if (callEdge[depth] < edges.length) {
                    int next = edges[callEdge[depth]++];
                    if (index[next] < 0) {
                        index[next] = low[next] = counter++;
                        stack[sp++] = next;
                        onStack[next] = true;
                        depth++;
                        callNode[depth] = next;
                        callEdge[depth] = 0;
                    } else if (onStack[next]) low[node] = Math.min(low[node], index[next]);
                    continue;
                }
                if (low[node] == index[node]) {
                    int w;
                    do {
                        w = stack[--sp];
                        onStack[w] = false;
                        comp[w] = comps;
                    } while (w != node);
                    comps++;
                }
                depth--;
                if (depth >= 0) low[callNode[depth]] = Math.min(low[callNode[depth]], low[node]);
            }
        }
        Map<Integer, List<Integer>> groups = new TreeMap<>();
        for (int node = 0; node < n; node++) groups.computeIfAbsent(comp[node], k -> new ArrayList<>()).add(node);
        int cut = 0;
        for (List<Integer> group : groups.values()) {
            if (group.size() < 2) continue;
            Set<Integer> members = new HashSet<>(group);
            // Value from outside the loop: some route input that is not a member (iron into the diamond loop).
            boolean inflow = false;
            int best = -1, bestRank = Integer.MAX_VALUE;
            for (int node : group) {
                int c = via[node];
                if (c < 0) continue;
                Conversion conv = conversions.get(c);
                for (int in : solver.inputs(c)) if (!members.contains(in) && !Double.isInfinite(v[in]) && v[in] > 0) inflow = true;
                if (conv.isChoice() || energyFarm(conv)) continue;
                // Taking apart first, then machines, then crafting; placing a block or filling a bucket only last:
                // those are how the world works, not where a loop makes its extra.
                int rank = DISASSEMBLY.matcher(conv.type() + " " + conv.id()).find() ? 0
                        : STRUCTURAL.contains(conv.type()) || conv.kind() != Conversion.Kind.RECIPE ? 3
                        : conv.type().contains("crafting") ? 2 : 1;
                if (rank < bestRank || rank == bestRank && conv.id().compareTo(conversions.get(best).id()) < 0) {
                    best = c;
                    bestRank = rank;
                }
            }
            if (!inflow || best < 0) continue;
            Conversion removed = conversions.get(best);
            if (!solver.excluded.add(removed.id())) continue;
            StringBuilder loop = new StringBuilder();
            group.stream().map(graph::name).filter(EconomyGraph::isItem).sorted().limit(6)
                    .forEach(name -> loop.append(loop.length() == 0 ? "" : ", ").append(name.substring(2)));
            multiplierLoops.add(String.format("%s [%s]: loop through %s", removed.id(), removed.type(), loop));
            cut++;
        }
        return cut;
    }

    /** The priced inputs of the conversion that priced a node: its edges in the route graph. */
    private int[] routeInputs(int node, double[] v, int[] via) {
        int c = via[node];
        if (c < 0 || Double.isInfinite(v[node])) return new int[0];
        int[] in = solver.inputs(c);
        int count = 0;
        for (int k : in) if (!Double.isInfinite(v[k])) count++;
        int[] out = new int[count];
        count = 0;
        for (int k : in) if (!Double.isInfinite(v[k])) out[count++] = k;
        return out;
    }

    /** A kill of a mob no recipe summons: its price is a danger-and-rarity guess, so it prices in phase 2. */
    private static boolean guessedKill(Conversion conv, Set<String> summoned) {
        if (conv.kind() != Conversion.Kind.LOOT || !conv.id().startsWith("kill:")) return false;
        for (Term t : conv.inputs()) if (summoned.contains(t.node())) return false;
        return true;
    }

    private static boolean chest(Conversion conv) {
        return conv.kind() == Conversion.Kind.LOOT && conv.id().startsWith("chest:");
    }

    /** A fuel burning into the pinned furnace tick: its gain is the price of time, reported rather than audited. */
    public boolean energyFarm(Conversion conv) {
        if (conv.kind() != Conversion.Kind.ENERGY || !pins.containsKey(EconomyGraph.FURNACE_TICK)) return false;
        for (Term t : conv.outputs()) if (t.node().equals(EconomyGraph.FURNACE_TICK)) return true;
        return false;
    }

    public EconomySolver.Result solve() {
        long start = System.nanoTime();
        anchorEnergy();
        for (String name : hints.keySet()) graph.node(name);
        for (String name : pins.keySet()) graph.node(name);
        solver = new EconomySolver(graph);
        exchangeRecipes.clear();
        for (Conversion conv : graph.conversions()) {
            if (conv.kind() == Conversion.Kind.RECIPE && config.exchange(conv.id(), conv.type())) {
                solver.excluded.add(conv.id());
                exchangeRecipes.add(conv.id() + " [" + conv.type() + "]");
            }
        }
        Map<String, Double> working = new HashMap<>(hints);
        // Phase 1 prices from what is measured: worldgen blocks from the census, and recipes (a summoning ritual is a
        // recipe for one kill). Guesses come second: mob kills priced by danger and spawn weight, boss shares and
        // chest loot only price what phase 1 could not reach. A guess may never set the price of something measured
        // (a summoned shulker's template melting into diamonds must not set the diamond price). Raising a guess is
        // safe: no one can buy a kill or a chest roll with EMC, so a high guess pays a farm more, it is not a loop.
        Set<String> summoned = new HashSet<>();
        for (Conversion conv : graph.conversions()) {
            if (conv.kind() != Conversion.Kind.RECIPE || config.exchange(conv.id(), conv.type())) continue;
            for (Term t : conv.outputs()) if (t.node().startsWith("m:")) summoned.add(t.node());
        }
        List<String> loot = new ArrayList<>();
        generators.clear();
        for (Conversion conv : graph.conversions()) {
            boolean generator = generator(conv);
            if ((chest(conv) || guessedKill(conv, summoned) || generator) && solver.excluded.add(conv.id())) {
                loot.add(conv.id());
                if (generator) generators.add(conv.id());
            }
        }
        Map<String, Double> measured = new HashMap<>();
        hints.forEach((name, value) -> {
            if (!guessed.contains(name)) measured.put(name, value);
        });
        facts.put("summonedMobs", summoned.size());
        facts.put("guessedSources", loot.size());
        long phase = System.nanoTime();
        EconomySolver.Result gathered = solver.solve(measured, pins);
        // A loop that multiplies an item (two diamonds in, eight out, with iron added) never shows a gain at its own
        // fixpoint: the solve just lowers the item until the loop breaks even. Cut such loops and solve again, so the
        // item keeps the price of its real source. They stay in the pack as free generation and are listed.
        int rounds = 0;
        StringBuilder times = new StringBuilder(String.format("%d", (System.nanoTime() - phase) / 1_000_000));
        while (rounds < MULTIPLIER_ROUNDS) {
            int cut = cutMultipliers(gathered);
            if (cut == 0) break;
            rounds++;
            long t = System.nanoTime();
            gathered = solver.solve(measured, pins);
            times.append(String.format(", %d (%d cut, %d attempts)", (System.nanoTime() - t) / 1_000_000, cut, solver.attempts));
        }
        notes.add(String.format("multiplier loops: %d cut in %d re-solves%s; solve ms: %s", multiplierLoops.size(), rounds,
                rounds == MULTIPLIER_ROUNDS ? " (round limit reached; loops may remain)" : "", times));
        notes.add(String.format("solve phase 1 (measured blocks + recipes): %d ms, %d attempts, %d exclusions",
                (System.nanoTime() - phase) / 1_000_000, solver.attempts, solver.dupeReports.size()));
        loot.forEach(solver.excluded::remove);
        solver.deferred = new boolean[graph.conversions().size()];
        Set<String> late = new HashSet<>(loot);
        for (int c = 0; c < graph.conversions().size(); c++) solver.deferred[c] = late.contains(graph.conversions().get(c).id());
        solver.lootBlocked = new boolean[graph.size()];
        // Phase 2 freezes what phase 1 priced: a chest or a kill is not repeatable, so loot-priced items may not lower a
        // gathered or crafted value (a chest template melting into diamonds must not set the diamond price).
        Map<String, Double> frozen = new HashMap<>(pins);
        for (int n = 0; n < graph.size(); n++) {
            solver.lootBlocked[n] = !Double.isInfinite(gathered.value[n]);
            if (solver.lootBlocked[n]) frozen.put(graph.name(n), gathered.value[n]);
        }
        phase = System.nanoTime();
        result = loot.isEmpty() ? gathered : solver.solve(working, frozen);
        // Phase 2 saw phase-1 values as pins; keep the routes that priced them for the report.
        if (result != gathered) for (int n = 0; n < graph.size(); n++) if (solver.lootBlocked[n]) result.via[n] = gathered.via[n];
        if (!loot.isEmpty()) {
            // ... and a chest item is worth at least what it can be turned into, so no consumer gains from it. One
            // pass, judged only against phase-1 values: raising from a raised value compounds around loops
            // (honeycomb <-> honeycomb block). Whatever this leaves inconsistent the publisher's repair lowers.
            boolean[] raise = new boolean[graph.size()];
            for (int n = 0; n < graph.size(); n++) raise[n] = !solver.lootBlocked[n] && !Double.isInfinite(result.value[n]);
            inferDownward(result.value, raise, true).forEach((name, value) -> result.value[graph.find(name)] = value);
        }
        notes.add(String.format("solve phase 2 (mob kills, boss items, chests): %d ms, %d attempts, %d exclusions",
                (System.nanoTime() - phase) / 1_000_000, solver.attempts, solver.dupeReports.size()));
        // Inferred values are written after the solve, never fed back as hints: an item nothing produces must not
        // become a cheap root for whatever it crafts. Each bound already keeps every consumer at gain <= 1.
        // Guesses may rise as later rounds price what they make (an item placed as an unpriced block whose drops are
        // priced): every inferred value is re-judged each round, so the bounds settle together instead of in the
        // order they were first found. Loops among guesses that would compound are cut by dropSoftConflicts.
        for (int round = 0; round < INFER_ROUNDS; round++) {
            boolean[] soft = new boolean[graph.size()];
            for (String name : inferred.keySet()) soft[graph.find(name)] = true;
            Map<String, Double> bounds = inferDownward(result.value, soft, false);
            if (bounds.isEmpty()) break;
            bounds.forEach((name, value) -> result.value[graph.find(name)] = value);
        }
        soft = new boolean[graph.size()];
        for (int n = 0; n < graph.size(); n++) {
            boolean chestPriced = solver.lootBlocked != null && !loot.isEmpty() && !solver.lootBlocked[n];
            soft[n] = !Double.isInfinite(result.value[n]) && (chestPriced || inferred.containsKey(graph.name(n)));
        }
        cutEnergyFarms(result.value);
        cutGenerators(result.value);
        int dropped = dropSoftConflicts(result.value);
        if (dropped > 0) notes.add("inferred or raised values dropped for contradicting a recipe: " + dropped);
        solveMillis = (System.nanoTime() - start) / 1_000_000;
        return result;
    }

    /**
     * Nodes valued by a guess rather than a repeatable route: downward inference, or chest loot (phase 2) and what
     * is made from it. The publisher withdraws a guess that contradicts a recipe instead of lowering real items.
     */
    public boolean[] soft;

    /** Items whose value was inferred or raised after the solve, rather than reached by a route. */
    public final Set<String> droppedSoft = new java.util.TreeSet<>();

    /**
     * An inferred or raised value is a guess for an item with no route of its own. When it contradicts a recipe
     * (a cheap inferred item crafting into a dearer inferred one, or a raised chest item its own block drop makes),
     * the guess is withdrawn and the item left unpriced. Letting the publisher lower real items to match a guess
     * would carry the guess into diamonds and ingots.
     */
    private int dropSoftConflicts(double[] v) {
        List<Conversion> conversions = graph.conversions();
        int dropped = 0;
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int c = 0; c < conversions.size(); c++) {
                Conversion conv = conversions.get(c);
                if (conv.isChoice() || conv.kind() == Conversion.Kind.LOOT || solver.excluded.contains(conv.id()) || energyFarm(conv)) continue;
                int[] in = solver.inputs(c), out = solver.outputs(c);
                double[] inAmt = solver.inputAmounts(c), outAmt = solver.outputAmounts(c);
                double cost = 0, made = 0;
                boolean softIn = false, softOut = false, priced = true;
                for (int k = 0; k < in.length && priced; k++) {
                    if (Double.isInfinite(v[in[k]])) priced = false;
                    else {
                        cost += inAmt[k] * v[in[k]];
                        softIn |= soft[in[k]];
                    }
                }
                if (!priced) continue;
                for (int k = 0; k < out.length; k++) {
                    if (Double.isInfinite(v[out[k]])) continue;
                    made += outAmt[k] * v[out[k]];
                    softOut |= soft[out[k]];
                }
                if (made <= cost * (1 + 1e-9) || !softIn && !softOut) continue;
                // Withdraw a forward guess before a raised one: a raised value already matches what the item makes, so
                // when a cheap loot-priced input (a molten-diamond bucket from a chest) meets a raised output (molten
                // diamond), the input is the stale one. Otherwise withdraw the over-valued outputs if any are guesses,
                // else the under-valued inputs.
                boolean forwardIn = false, forwardOut = false;
                for (int node : in) forwardIn |= soft[node] && !inferred.containsKey(graph.name(node)) && !Double.isInfinite(v[node]);
                for (int node : out) forwardOut |= soft[node] && !inferred.containsKey(graph.name(node)) && !Double.isInfinite(v[node]);
                boolean onlyForward = forwardIn != forwardOut;
                int[] side = onlyForward ? (forwardIn ? in : out) : softOut ? out : in;
                for (int node : side) {
                    if (!soft[node] || Double.isInfinite(v[node])) continue;
                    if (onlyForward && inferred.containsKey(graph.name(node))) continue;
                    v[node] = Double.POSITIVE_INFINITY;
                    String name = graph.name(node);
                    inferred.remove(name);
                    hintSource.remove(name);
                    droppedSoft.add(name);
                    dropped++;
                    changed = true;
                }
            }
        }
        return dropped;
    }

    /**
     * For an item with no value: if {@code X + Y -> Z} and Z and Y are priced, X is worth at least
     * {@code v(Z) - v(Y)}. The tightest (largest) bound is used, so every recipe consuming X still
     * satisfies outputs ≤ inputs.
     */
    private static final int INFER_ROUNDS = 12;

    /** Nodes a guess may be written to: items, and the blocks, fluids and chemicals they pass through. */
    private boolean inferable(String name) {
        if (EconomyGraph.isItem(name)) return config.publishable(name.substring(2));
        return name.startsWith("b:") || name.startsWith("f:") || name.startsWith("c:") || name.startsWith("ti:")
                || name.startsWith("tf:") || name.startsWith("alt:");
    }

    /**
     * @param raise    nodes already valued that may rise to a tighter bound
     * @param phaseOne judge chest items only against phase-1 values (see {@link #solve()})
     */
    Map<String, Double> inferDownward(double[] v, boolean[] raise, boolean phaseOne) {
        Map<String, Double> bounds = new HashMap<>();
        List<Conversion> conversions = graph.conversions();
        for (int node = 0; node < graph.size(); node++) {
            boolean raising = raise != null && raise[node];
            if (!Double.isInfinite(v[node]) && !raising) continue;
            String name = graph.name(node);
            if (!inferable(name)) continue;
            double best = raising && !Double.isInfinite(v[node]) ? v[node] * (1 + 1e-9) : 0;
            String bestBy = null;
            for (int c : solver.consumers(node)) {
                Conversion conv = conversions.get(c);
                if (solver.excluded.contains(conv.id())) continue;
                if (conv.isChoice()) {
                    // A tag member may not undercut its tag: every recipe taking the tag would get it cheaper.
                    int tag = solver.outputs(c)[0];
                    if (tag != node && !Double.isInfinite(v[tag]) && v[tag] > best) {
                        best = v[tag];
                        bestBy = conv.id();
                    }
                    continue;
                }
                if (conv.kind() != Conversion.Kind.RECIPE && conv.kind() != Conversion.Kind.DROP) continue;
                double others = 0, amount = 0;
                boolean ok = true;
                int[] in = solver.inputs(c);
                double[] inAmt = solver.inputAmounts(c);
                for (int k = 0; k < in.length && ok; k++) {
                    if (in[k] == node) amount += inAmt[k];
                    else if (Double.isInfinite(v[in[k]]) || phaseOne && !solver.lootBlocked[in[k]]) ok = false;
                    else others += inAmt[k] * v[in[k]];
                }
                double made = 0;
                int[] out = solver.outputs(c);
                for (int k = 0; k < out.length && ok; k++) {
                    if (out[k] == node || Double.isInfinite(v[out[k]]) || phaseOne && !solver.lootBlocked[out[k]]) ok = false;
                    else made += solver.outputAmounts(c)[k] * v[out[k]];
                }
                if (!ok || amount <= 0) continue;
                double bound = (made - others) / amount;
                if (bound > best) {
                    best = bound;
                    bestBy = conv.id();
                }
            }
            if (bestBy != null) {
                bounds.put(name, best);
                inferred.put(name, bestBy);
                if (phaseOne) hintSource.put(name, "loot item raised to what " + bestBy + " makes of it");
                else if (!hintSource.getOrDefault(name, "").startsWith("loot item")) hintSource.put(name, "downward inference from " + bestBy);
            }
        }
        return bounds;
    }

    public double value(String node) {
        Integer n = graph.find(node);
        return n == null ? Double.POSITIVE_INFINITY : result.value[n];
    }

    static String fmt(double d) {
        return d == Math.rint(d) ? Long.toString((long) d) : String.format("%.3g", d);
    }
}
