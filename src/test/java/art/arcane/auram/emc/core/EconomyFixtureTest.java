package art.arcane.auram.emc.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Fixtures for the computed EMC economy: every loop the 1.0.314 precision experiment found, and each rule. */
public class EconomyFixtureTest {
    private static final double EPS = 1e-9;

    private static final class Fixture {
        final RegistryIndex registry = new RegistryIndex();
        final CensusData census = new CensusData();
        final HintConfig config;
        EconomyModel model;
        Publisher publisher;
        Audit audit;
        final List<Conversion> conversions = new ArrayList<>();
        private final Map<String, Double> hints = new LinkedHashMap<>();
        private final List<RecipeRecord> records = new ArrayList<>();

        Fixture() throws IOException {
            config = HintConfig.load(null);
        }

        Fixture items(String... ids) {
            for (String id : ids) registry.items.add(id);
            return this;
        }

        Fixture recipe(String id, Map<String, Double> in, Map<String, Double> out) {
            List<Term> inputs = new ArrayList<>();
            in.forEach((n, a) -> inputs.add(new Term(n, a)));
            List<Term> outputs = new ArrayList<>();
            out.forEach((n, a) -> outputs.add(new Term(n, a)));
            conversions.add(new Conversion(id, "test", inputs, outputs, Conversion.Kind.RECIPE));
            return this;
        }

        Fixture json(String id, String json) {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            records.add(new RecipeRecord(id, o.get("type").getAsString(), o.get("type").getAsString(), false, o, List.of(), null, 0, false));
            return this;
        }

        Fixture hint(String node, double value) {
            hints.put(node, value);
            return this;
        }

        Fixture solve() throws IOException {
            model = new EconomyModel(registry, census, config, RecipeSchemas.load());
            for (RecipeRecord r : records) model.addRecipe(r);
            for (Conversion c : conversions) model.graph.add(c);
            model.addImplicit();
            model.hints.putAll(hints);
            hints.keySet().forEach(h -> model.hintSource.put(h, "fixture"));
            model.solve();
            publisher = new Publisher(model);
            publisher.publish();
            audit = new Audit(model, publisher).run();
            return this;
        }

        double v(String node) {
            return model.value(node);
        }

        double published(String node) {
            return publisher.published(node);
        }

        void assertNoExploits() {
            assertTrue("strict exploits: " + audit.exploits, audit.exploits.isEmpty());
        }
    }

    private static Map<String, Double> m(Object... kv) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], ((Number) kv[i + 1]).doubleValue());
        return out;
    }

    private static CensusData.BlockDrops block(String block, String item, CensusData.Variant... variants) {
        return new CensusData.BlockDrops(block, item, List.of(variants), 3);
    }

    // ---- 1.0.314 loops -------------------------------------------------------------------------------------------

    @Test
    public void nuggetsAndIngotsHaveNoLoop() throws IOException {
        Fixture f = new Fixture().items("minecraft:gold_ingot", "minecraft:gold_nugget", "minecraft:raw_gold")
                .hint("i:minecraft:raw_gold", 1.2345)
                .recipe("smelt", m("i:minecraft:raw_gold", 1), m("i:minecraft:gold_ingot", 1))
                .recipe("to_nuggets", m("i:minecraft:gold_ingot", 1), m("i:minecraft:gold_nugget", 9))
                .recipe("to_ingot", m("i:minecraft:gold_nugget", 9), m("i:minecraft:gold_ingot", 1))
                .solve();
        assertEquals(f.v("i:minecraft:gold_ingot") / 9, f.v("i:minecraft:gold_nugget"), EPS);
        assertTrue(9 * f.published("i:minecraft:gold_nugget") <= f.published("i:minecraft:gold_ingot") + EPS);
        f.assertNoExploits();
    }

    @Test
    public void slimeBlockMatchesNineSlimeballs() throws IOException {
        Fixture f = new Fixture().items("minecraft:slime_ball", "minecraft:slime_block")
                .hint("i:minecraft:slime_ball", 0.777)
                .recipe("block", m("i:minecraft:slime_ball", 9), m("i:minecraft:slime_block", 1))
                .recipe("unblock", m("i:minecraft:slime_block", 1), m("i:minecraft:slime_ball", 9))
                .solve();
        assertEquals(9 * f.v("i:minecraft:slime_ball"), f.v("i:minecraft:slime_block"), EPS);
        f.assertNoExploits();
    }

    @Test
    public void crackedBricksThroughCrusherCannotMakeStone() throws IOException {
        Fixture f = new Fixture().items("minecraft:stone", "minecraft:cobblestone", "minecraft:stone_bricks", "minecraft:cracked_stone_bricks",
                        "minecraft:gravel", "minecraft:coal");
        f.registry.burnTicks.put("minecraft:coal", 1600);
        f.hint("i:minecraft:stone", 0.01).hint("i:minecraft:coal", 1.0).hint("i:minecraft:gravel", 0.05)
                .recipe("smelt_cobble", m("i:minecraft:cobblestone", 1, EconomyGraph.FURNACE_TICK, 200), m("i:minecraft:stone", 1))
                .recipe("stone_cobble", m("i:minecraft:stone", 1), m("i:minecraft:cobblestone", 1))
                .recipe("bricks", m("i:minecraft:stone", 4), m("i:minecraft:stone_bricks", 4))
                .recipe("crack", m("i:minecraft:stone_bricks", 1, EconomyGraph.FURNACE_TICK, 200), m("i:minecraft:cracked_stone_bricks", 1))
                .recipe("crusher", m("i:minecraft:cracked_stone_bricks", 1, EconomyGraph.FE, 4000),
                        m("i:minecraft:stone", 1, "i:minecraft:gravel", 0.25))
                .solve();
        f.assertNoExploits();
        assertTrue(f.v("i:minecraft:cracked_stone_bricks") >= f.v("i:minecraft:stone_bricks"));
    }

    // ---- world rules ---------------------------------------------------------------------------------------------

    @Test
    public void fortuneOrePlacementIsPricedIn() throws IOException {
        Fixture f = new Fixture().items("minecraft:diamond", "minecraft:diamond_ore");
        f.registry.blockItems.put("minecraft:diamond_ore", "minecraft:diamond_ore");
        f.census.blocks.add(block("minecraft:diamond_ore", "minecraft:diamond_ore",
                new CensusData.Variant("minecraft:netherite_pickaxe", m("minecraft:diamond", 2.2)),
                new CensusData.Variant("minecraft:netherite_pickaxe+silk", m("minecraft:diamond_ore", 1))));
        f.hint("b:minecraft:diamond_ore", 11).solve();
        assertEquals(11, f.v("i:minecraft:diamond_ore"), EPS);
        assertEquals(5, f.v("i:minecraft:diamond"), EPS);
        assertTrue(2.2 * f.published("i:minecraft:diamond") <= f.published("i:minecraft:diamond_ore") + EPS);
        f.assertNoExploits();
    }

    @Test
    public void worldTransmutationMakesSandAndGlassEqual() throws IOException {
        Fixture f = new Fixture().items("minecraft:sand", "minecraft:glass", "minecraft:coal");
        f.registry.blockItems.put("minecraft:sand", "minecraft:sand");
        f.registry.blockItems.put("minecraft:glass", "minecraft:glass");
        f.registry.burnTicks.put("minecraft:coal", 1600);
        f.census.blocks.add(block("minecraft:sand", "minecraft:sand", new CensusData.Variant("minecraft:netherite_shovel", m("minecraft:sand", 1))));
        f.census.blocks.add(block("minecraft:glass", "minecraft:glass", new CensusData.Variant("minecraft:netherite_pickaxe+silk", m("minecraft:glass", 1))));
        f.census.transmutations.add(new String[]{"minecraft:sand", "minecraft:glass", null});
        f.census.transmutations.add(new String[]{"minecraft:glass", "minecraft:sand", null});
        f.hint("b:minecraft:sand", 0.02).hint("i:minecraft:coal", 1)
                .recipe("smelt_glass", m("i:minecraft:sand", 1, EconomyGraph.FURNACE_TICK, 200), m("i:minecraft:glass", 1))
                .solve();
        assertEquals(f.v("i:minecraft:sand"), f.v("i:minecraft:glass"), EPS);
        f.assertNoExploits();
    }

    // ---- recipe shapes -------------------------------------------------------------------------------------------

    @Test
    public void multiOutputChanceCreditsByproducts() throws IOException {
        Fixture f = new Fixture().items("a:ore", "a:dust", "a:gem")
                .hint("i:a:ore", 10).hint("i:a:dust", 3)
                .recipe("grind", m("i:a:ore", 1), m("i:a:dust", 2, "i:a:gem", 0.5))
                .solve();
        // ore 10 = 2 dust (6) + 0.5 gem, so the gem takes the remaining 4 / 0.5
        assertEquals(8, f.v("i:a:gem"), EPS);
        f.assertNoExploits();
    }

    @Test
    public void tagIngredientCostsCheapestMember() throws IOException {
        Fixture f = new Fixture().items("a:copper_ingot", "b:copper_ingot", "a:wire");
        f.registry.itemTags.put("forge:ingots/copper", List.of("a:copper_ingot", "b:copper_ingot"));
        f.hint("i:a:copper_ingot", 4).hint("i:b:copper_ingot", 3)
                .json("wire", "{\"type\":\"minecraft:crafting_shapeless\",\"ingredients\":[{\"tag\":\"forge:ingots/copper\"}],\"result\":{\"item\":\"a:wire\",\"count\":2}}")
                .solve();
        assertEquals(1.5, f.v("i:a:wire"), EPS);
        f.assertNoExploits();
    }

    @Test
    public void glassPanesGetFractionalValues() throws IOException {
        Fixture f = new Fixture().items("minecraft:glass", "minecraft:glass_pane")
                .hint("i:minecraft:glass", 0.031)
                .json("pane", "{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"###\",\"###\"],\"key\":{\"#\":{\"item\":\"minecraft:glass\"}},"
                        + "\"result\":{\"item\":\"minecraft:glass_pane\",\"count\":16}}")
                .solve();
        assertEquals(6 * 0.031 / 16, f.v("i:minecraft:glass_pane"), EPS);
        assertTrue(f.published("i:minecraft:glass_pane") > 0 && f.published("i:minecraft:glass_pane") < 1);
    }

    // ---- energy and XP -------------------------------------------------------------------------------------------

    @Test
    public void coalPricesFeAndMachineSteps() throws IOException {
        Fixture f = new Fixture().items("minecraft:coal", "a:ore", "a:dust");
        f.registry.burnTicks.put("minecraft:coal", 1600);
        f.hint("i:minecraft:coal", 2.0).hint("i:a:ore", 5)
                .recipe("pulverize", m("i:a:ore", 1, EconomyGraph.FE, 4000), m("i:a:dust", 2))
                .solve();
        double fePerTick = (Double) f.model.facts.get("fePerBurnTick");
        assertEquals(12, fePerTick, EPS);
        double fe = 2.0 / 1600 / 12;
        assertEquals(fe, f.v(EconomyGraph.FE), EPS);
        assertEquals((5 + 4000 * fe) / 2, f.v("i:a:dust"), EPS);
        f.assertNoExploits();
    }

    @Test
    public void smeltingOutputsXp() throws IOException {
        Fixture f = new Fixture().items("minecraft:cactus", "minecraft:green_dye", "minecraft:coal");
        f.registry.burnTicks.put("minecraft:coal", 1600);
        f.hint("i:minecraft:cactus", 0.4).hint("i:minecraft:coal", 1.6).hint("i:minecraft:green_dye", 0.3)
                .json("dye", "{\"type\":\"minecraft:smelting\",\"ingredient\":{\"item\":\"minecraft:cactus\"},\"result\":\"minecraft:green_dye\","
                        + "\"experience\":1.0,\"cookingtime\":200}")
                .solve();
        // cactus 0.4 + 200 ticks at 0.001 = 0.6, the dye takes 0.3, so 1 XP costs 0.3
        assertEquals(0.3, f.v(EconomyGraph.XP), EPS);
        f.assertNoExploits();
    }

    @Test
    public void enchantmentRollCostSplitsAcrossResults() {
        List<CensusData.Enchant> enchants = List.of(
                new CensusData.Enchant("a:common", 10, 1, 1, false, true, List.<int[]>of(new int[]{1, 60}), List.of()),
                new CensusData.Enchant("a:rare", 1, 1, 1, false, true, List.<int[]>of(new int[]{1, 60}), List.of()),
                new CensusData.Enchant("a:treasure", 2, 1, 2, true, true, List.<int[]>of(new int[]{1, 60}, new int[]{1, 60}), List.of()));
        EnchantPricing pricing = new EnchantPricing().compute(enchants, 0.01, 1.0, 30, 3, 3);
        assertEquals(306, pricing.xpPerRoll);
        assertEquals(306 * 0.01 + 3, pricing.rollCost, EPS);
        assertEquals(2, pricing.results);
        // the expected value of one roll's results equals the roll cost: Σ P·v = rollCost
        double expected = 0;
        for (Map.Entry<String, Double> p : pricing.probability.entrySet()) {
            String[] parts = p.getKey().split("@");
            expected += p.getValue() * pricing.value(parts[0], Integer.parseInt(parts[1]));
        }
        assertEquals(pricing.rollCost, expected, 1e-9);
        assertTrue(pricing.value("a:rare", 1) > pricing.value("a:common", 1));
        assertTrue(pricing.value("a:treasure", 1) > 0);
        assertTrue(pricing.value("a:treasure", 1) >= pricing.value("a:treasure", 2) / 2 - EPS);
    }

    // ---- solver rules --------------------------------------------------------------------------------------------

    @Test
    public void downwardInferencePricesConsumedOnlyItems() throws IOException {
        Fixture f = new Fixture().items("a:x", "a:y", "a:z")
                .hint("i:a:y", 2).hint("i:a:z", 7)
                .recipe("combine", m("i:a:x", 1, "i:a:y", 1), m("i:a:z", 1))
                .solve();
        assertEquals(5, f.v("i:a:x"), EPS);
        assertTrue(f.model.inferred.containsKey("i:a:x"));
        f.assertNoExploits();
    }

    @Test
    public void quantizeRepairRemovesRoundingGains() throws IOException {
        Fixture f = new Fixture().items("a:ingot", "a:nugget", "a:block", "a:plate")
                .hint("i:a:ingot", 1.23456789)
                .recipe("nuggets", m("i:a:ingot", 1), m("i:a:nugget", 9))
                .recipe("ingot", m("i:a:nugget", 9), m("i:a:ingot", 1))
                .recipe("block", m("i:a:ingot", 9), m("i:a:block", 1))
                .recipe("unblock", m("i:a:block", 1), m("i:a:ingot", 9))
                .recipe("plates", m("i:a:ingot", 2), m("i:a:plate", 3))
                .recipe("unplate", m("i:a:plate", 3), m("i:a:ingot", 2))
                .solve();
        for (long u : f.publisher.units.values()) assertTrue(u >= 1);
        f.assertNoExploits();
    }

    @Test
    public void waterFedFuelLoopKeepsCoalPricedEnergy() throws IOException {
        Fixture f = new Fixture().items("minecraft:coal", "a:bucket", "a:water_bucket", "a:ore", "a:ingot");
        f.registry.burnTicks.put("minecraft:coal", 1600);
        f.registry.burnTicks.put("a:water_bucket", 200);
        f.registry.remainders.put("a:water_bucket", "a:bucket");
        f.hint("i:minecraft:coal", 1.6).hint("i:a:bucket", 3).hint("i:a:ore", 1)
                .recipe("fill", m("i:a:bucket", 1, "f:minecraft:water", 1000), m("i:a:water_bucket", 1))
                .recipe("smelt", m("i:a:ore", 1, EconomyGraph.FURNACE_TICK, 200), m("i:a:ingot", 1))
                .solve();
        assertEquals("energy keeps coal's price", 1.6 / 1600, f.v(EconomyGraph.FURNACE_TICK), EPS);
        assertTrue("water-fed fuel is an energy farm", f.model.energyLoops.stream().anyMatch(l -> l.startsWith("fuel:a:water_bucket:")));
        assertTrue(f.v("i:a:ingot") > 1.1);
        f.assertNoExploits();
    }

    @Test
    public void lootOnlyPricesWhatGatheringLeavesUnpriced() throws IOException {
        Fixture f = new Fixture().items("a:gem", "a:bone");
        f.hint("i:a:gem", 50).hint("loot:a:chest", 2)
                .recipe("dummy", m("i:a:gem", 1), m("i:a:gem", 1));
        f.conversions.add(new Conversion("chest:a:chest", "chest_loot", List.of(new Term("loot:a:chest", 1)),
                List.of(new Term("i:a:gem", 5), new Term("i:a:bone", 4)), Conversion.Kind.LOOT));
        f.solve();
        assertEquals(50, f.v("i:a:gem"), EPS);
        assertEquals(0.5, f.v("i:a:bone"), EPS);
        f.assertNoExploits();
    }

    @Test
    public void machineTimeIsPricedFromCoalOre() throws IOException {
        Fixture f = new Fixture().items("minecraft:coal", "minecraft:coal_ore", "a:ore", "a:dust", "a:plank");
        f.registry.blockItems.put("minecraft:coal_ore", "minecraft:coal_ore");
        f.registry.burnTicks.put("a:plank", 300);
        f.census.blocks.add(block("minecraft:coal_ore", "minecraft:coal_ore",
                new CensusData.Variant("minecraft:netherite_pickaxe", m("minecraft:coal", 2))));
        f.hint("b:minecraft:coal_ore", 3.2).hint("i:a:ore", 1).hint("i:a:plank", 0.001)
                .json("press", "{\"type\":\"x:press\",\"ingredients\":[{\"item\":\"a:ore\"}],\"processingTime\":50,\"results\":[{\"item\":\"a:dust\"}]}")
                .solve();
        double tick = 1.6 / 1600;
        assertEquals(tick, f.v(EconomyGraph.FURNACE_TICK), EPS);
        assertEquals(1 + 50 * tick, f.v("i:a:dust"), 1e-6);
        assertTrue("cheap fuel is an energy farm, not an exploit", f.model.energyLoops.stream().anyMatch(l -> l.startsWith("fuel:a:plank:")));
        f.assertNoExploits();
    }

    @Test
    public void lootItemsCannotLowerGatheredValues() throws IOException {
        Fixture f = new Fixture().items("a:diamond", "a:template");
        f.hint("i:a:diamond", 40).hint("loot:a:chest", 2)
                .recipe("melt_template", m("i:a:template", 1), m("i:a:diamond", 5));
        f.conversions.add(new Conversion("chest:a:chest", "chest_loot", List.of(new Term("loot:a:chest", 1)),
                List.of(new Term("i:a:template", 1)), Conversion.Kind.LOOT));
        f.solve();
        assertEquals(40, f.v("i:a:diamond"), EPS);
        assertTrue("template worth at least its diamonds", f.v("i:a:template") >= 200 - 1e-6);
        f.assertNoExploits();
    }

    @Test
    public void dupeCyclesAreExcludedAndReported() throws IOException {
        Fixture f = new Fixture().items("a:ingot", "a:gear")
                .hint("i:a:ingot", 1)
                .recipe("gear", m("i:a:ingot", 4), m("i:a:gear", 1))
                .recipe("recycle_gear", m("i:a:gear", 1), m("i:a:ingot", 5))
                .solve();
        assertEquals(1, f.model.solver.dupeReports.size());
        assertTrue(f.v("i:a:ingot") > 0.5);
    }

    @Test
    public void auditFindsSeededExploit() throws IOException {
        Fixture f = new Fixture().items("a:cheap", "a:dear")
                .hint("i:a:cheap", 1).hint("i:a:dear", 10)
                .solve();
        // a conversion the solver never saw: the audit must still judge it against published values
        f.model.graph.add(new Conversion("seeded", "test", List.of(new Term("i:a:cheap", 1)), List.of(new Term("i:a:dear", 1)), Conversion.Kind.RECIPE));
        EconomySolver solver = new EconomySolver(f.model.graph);
        f.model.solver = solver;
        Audit audit = new Audit(f.model, f.publisher);
        f.publisher.shadow = f.publisher.shadowPrices();
        audit.run();
        assertEquals(1, audit.exploits.size());
        assertEquals("seeded", audit.exploits.get(0).id());
    }

    // ---- display -------------------------------------------------------------------------------------------------

    @Test
    public void displayFormatting() {
        assertEquals("0", EmcFormat.format(0, 1000));
        assertEquals("0.001", EmcFormat.format(1, 1000));
        assertEquals("0.007", EmcFormat.format(7, 1000));
        assertEquals("0.010", EmcFormat.format(10, 1000));
        assertEquals("0.045", EmcFormat.format(45, 1000));
        assertEquals("0.099", EmcFormat.format(99, 1000));
        assertEquals("0.12", EmcFormat.format(123, 1000));
        assertEquals("0.99", EmcFormat.format(999, 1000));
        assertEquals("1", EmcFormat.format(1000, 1000));
        assertEquals("1", EmcFormat.format(1999, 1000));
        assertEquals("8,192", EmcFormat.format(8_192_000, 1000));
        assertEquals("1,234,567", EmcFormat.format(1_234_567_890L, 1000));
        assertEquals("0.12", EmcFormat.format(12, 100));
    }

    // ---- gathering effort and guesses ----------------------------------------------------------------------------

    /** Overworld: 35,000 stone per chunk, a sand desert mostly on top, diamond ore buried. */
    private static Fixture overworld() throws IOException {
        Fixture f = new Fixture().items("minecraft:stone", "minecraft:sand", "minecraft:diamond", "minecraft:rotten_flesh");
        f.census.worldgen.put("minecraft:overworld", new CensusData.Dimension(200,
                m2("minecraft:stone", 7_000_000L, "minecraft:sand", 37_000L, "minecraft:diamond_ore", 2_400L),
                m2("minecraft:stone", 20_000L, "minecraft:sand", 30_000L, "minecraft:diamond_ore", 2L)));
        f.census.blocks.add(block("minecraft:stone", "minecraft:stone", new CensusData.Variant("minecraft:netherite_pickaxe+silk", m("minecraft:stone", 1))));
        f.census.blocks.add(block("minecraft:sand", "minecraft:sand", new CensusData.Variant("minecraft:netherite_shovel", m("minecraft:sand", 1))));
        f.census.blocks.add(block("minecraft:diamond_ore", null, new CensusData.Variant("minecraft:netherite_pickaxe", m("minecraft:diamond", 2.2))));
        return f;
    }

    private static Map<String, Long> m2(Object... kv) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], ((Number) kv[i + 1]).longValue());
        return out;
    }

    @Test
    public void surfaceBlocksPriceLikeStoneAndOresKeepTheirRarity() throws IOException {
        Fixture f = overworld().solve();
        double stone = f.v("i:minecraft:stone");
        assertEquals(0.01, stone, 1e-6);
        // 150 sand per chunk lie on top: one dig plus a scan of 256 / 150 columns at 1/16 each.
        assertEquals(0.01 * (1 + 256 / 150.0 / 16), f.v("i:minecraft:sand"), 1e-9);
        // By volume share alone sand would be 189x stone.
        assertTrue(f.v("i:minecraft:sand") < 1.2 * stone);
        // Diamond ore is almost never on top, so it keeps its volume share: 2,917x stone per ore, 2.2 diamonds each.
        assertEquals(0.01 * 7_000_000 / 2_400 / 2.2, f.v("i:minecraft:diamond"), 1e-9);
        f.assertNoExploits();
    }

    @Test
    public void guessedMobDropCannotUndercutAMeasuredItem() throws IOException {
        Fixture f = overworld().items("test:template");
        f.census.mobs.add(new CensusData.Mob("minecraft:zombie", "monster", 20, 3, 0, Map.of("minecraft:overworld", 0.1),
                m("minecraft:rotten_flesh", 1), null));
        // Never spawns naturally: priced by a guess (0.5 x danger 2 x rarity 5 x tier 2 = 10 per kill).
        f.census.mobs.add(new CensusData.Mob("test:shulker", "monster", 30, 4, 0, Map.of(), m("test:template", 0.4), null));
        f.recipe("melt_template", m("i:test:template", 1), m("i:minecraft:diamond", 5));
        f.solve();
        double diamond = 0.01 * 7_000_000 / 2_400 / 2.2;
        // Before: the guess made a template 25, so a diamond 5. Now the ore sets it, and the template rises to match.
        assertEquals(diamond, f.v("i:minecraft:diamond"), 1e-9);
        assertTrue(f.v("i:test:template") >= 5 * diamond - 1e-9);
        f.assertNoExploits();
    }

    @Test
    public void withdrawnGuessStaysUnpricedWhenPublishing() throws IOException {
        Fixture f = overworld().items("test:dust", "test:grav_ore", "test:grav_ingot", "test:jukebox");
        f.census.mobs.add(new CensusData.Mob("minecraft:zombie", "monster", 20, 3, 0, Map.of("minecraft:overworld", 0.1),
                m("minecraft:rotten_flesh", 1), null));
        // A guessed kill prices dust cheaply; dust becomes ore, ore an ingot, the ingot a jukebox that crushes to a
        // diamond. The model raises the ingot to the jukebox and withdraws the ore; the integer pass must not re-derive
        // the ore from the dust and carry it on (aether gravitite, 2026-12-10: published diamond 2.8 against 10.4).
        f.census.mobs.add(new CensusData.Mob("test:shulker", "monster", 30, 4, 0, Map.of(), m("test:dust", 8), null));
        f.recipe("poison", m("i:test:dust", 1), m("i:test:grav_ore", 1));
        f.recipe("smelt", m("i:test:grav_ore", 1), m("i:test:grav_ingot", 1));
        f.recipe("grav_jukebox", m("i:test:grav_ingot", 1), m("i:test:jukebox", 1));
        f.recipe("jukebox", m("i:minecraft:diamond", 1), m("i:test:jukebox", 1));
        f.recipe("crush_jukebox", m("i:test:jukebox", 1), m("i:minecraft:diamond", 1));
        f.solve();
        double diamond = f.v("i:minecraft:diamond");
        assertEquals(0.01 * 7_000_000 / 2_400 / 2.2, diamond, 1e-9);
        assertTrue("published diamond " + f.published("i:minecraft:diamond") + " vs solved " + diamond,
                f.published("i:minecraft:diamond") >= 0.99 * diamond);
        assertTrue("withdrawn ore published at " + f.published("i:test:grav_ore"), Double.isNaN(f.published("i:test:grav_ore")));
        assertTrue("ingot published at " + f.published("i:test:grav_ingot"), f.published("i:test:grav_ingot") >= 0.99 * diamond);
        f.assertNoExploits();
    }

    @Test
    public void summonRitualPricesTheMobItSummons() throws IOException {
        Fixture f = overworld().items("test:template", "minecraft:shulker_shell");
        f.census.mobs.add(new CensusData.Mob("minecraft:zombie", "monster", 20, 3, 0, Map.of("minecraft:overworld", 0.1),
                m("minecraft:rotten_flesh", 1), null));
        f.census.mobs.add(new CensusData.Mob("test:shulker", "monster", 30, 4, 0, Map.of(), m("minecraft:shulker_shell", 1), null));
        f.json("test:possess", "{\"type\":\"occultism:ritual\",\"entity_to_summon\":\"test:shulker\","
                + "\"ingredients\":[{\"item\":\"minecraft:sand\"},{\"item\":\"minecraft:sand\"}],"
                + "\"result\":{\"item\":\"minecraft:shulker_shell\"}}");
        f.hint(EconomyGraph.FURNACE_TICK, 1e-5).solve();
        // The ritual costs two sand and its time and summons one shulker; the shell is what the kill drops, not the
        // display result, and the guess (10 per kill) no longer applies.
        assertEquals(2 * f.v("i:minecraft:sand") + 100 * 1e-5, f.v("m:test:shulker"), 1e-9);
        assertEquals(f.v("m:test:shulker"), f.v("i:minecraft:shulker_shell"), 1e-9);
        f.assertNoExploits();
    }

    @Test
    public void loopThatMultipliesAnItemIsCutNotPriced() throws IOException {
        // Upgradable Tools + Tinkers: 7 iron and 2 diamonds make a diamond chestplate, which melts into 8 diamonds.
        Fixture f = new Fixture().items("minecraft:diamond", "minecraft:iron_ingot", "minecraft:leather_chestplate",
                        "test:upgrade", "minecraft:diamond_chestplate")
                .hint("i:minecraft:diamond", 13).hint("i:minecraft:iron_ingot", 0.6).hint("i:minecraft:leather_chestplate", 0.5)
                .recipe("craft_upgrade", m("i:minecraft:iron_ingot", 7, "i:minecraft:diamond", 1), m("i:test:upgrade", 1))
                .recipe("smith_chestplate", m("i:test:upgrade", 1, "i:minecraft:leather_chestplate", 1, "i:minecraft:diamond", 1),
                        m("i:minecraft:diamond_chestplate", 1))
                .recipe("tconstruct:smeltery/melting/diamond/chestplate", m("i:minecraft:diamond_chestplate", 1), m("i:minecraft:diamond", 8))
                .solve();
        assertEquals(13, f.v("i:minecraft:diamond"), 1e-9);
        assertEquals(1, f.model.multiplierLoops.size());
        assertTrue(f.model.multiplierLoops.get(0), f.model.multiplierLoops.get(0).startsWith("tconstruct:smeltery/melting/diamond/chestplate"));
        f.assertNoExploits();
    }

    @Test
    public void generatorDoesNotSetTheGatheredPrice() throws IOException {
        // Create Ore Excavation: a drill on an infinite vein makes a diamond from 400 ticks of power and nothing else.
        Fixture f = new Fixture().items("minecraft:diamond", "test:only_drilled")
                .hint("i:minecraft:diamond", 13).hint(EconomyGraph.FURNACE_TICK, 0.001)
                .recipe("createoreexcavation:drilling/diamond", m(EconomyGraph.FURNACE_TICK, 400), m("i:minecraft:diamond", 1))
                .recipe("drill_only", m(EconomyGraph.FURNACE_TICK, 400), m("i:test:only_drilled", 1))
                .solve();
        assertEquals(13, f.v("i:minecraft:diamond"), 1e-9);
        assertEquals(0.4, f.v("i:test:only_drilled"), 1e-9);
        assertEquals(f.model.freeGenerators.toString(), 1, f.model.freeGenerators.size());
        assertTrue(f.model.freeGenerators.get(0).startsWith("createoreexcavation:drilling/diamond"));
        f.assertNoExploits();
    }
}
