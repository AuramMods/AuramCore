package art.arcane.auram.emc;

import art.arcane.auram.compat.projecte.EmcThermals;
import art.arcane.auram.emc.core.Conversion;
import art.arcane.auram.emc.core.EconomyGraph;
import art.arcane.auram.emc.core.EconomyRun;
import art.arcane.auram.emc.core.Term;
import moze_intel.projecte.api.ItemInfo;
import moze_intel.projecte.api.proxy.IEMCProxy;
import moze_intel.projecte.emc.EMCMappingHandler;
import moze_intel.projecte.gameObjs.block_entities.CollectorMK1BlockEntity;
import moze_intel.projecte.utils.Constants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.items.IItemHandler;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Runtime check of the published economy inside the real pack: assembles sampled recipes and compares
 * ProjectE purchase and burn values, runs a Mekanism and a Thermal machine to completion in the world,
 * and measures collector output and heat in diamonds. Receipts go to auram/emc/probe/receipts.txt.
 */
public final class EmcProbe {
    private static final double STRICT = 1 + art.arcane.auram.emc.core.Publisher.TOLERANCE;
    private static EmcProbe running;

    private final MinecraftServer server;
    private final ServerLevel level;
    private final Consumer<String> report;
    private final List<String> receipts = new ArrayList<>();
    private final ArrayDeque<Step> steps = new ArrayDeque<>();
    private int failures;
    private double maxGain;
    private String maxGainId = "";

    private interface Step {
        /** @return true when finished */
        boolean tick();
    }

    private EmcProbe(MinecraftServer server, Consumer<String> report) {
        this.server = server;
        this.level = server.overworld();
        this.report = report;
    }

    public static synchronized String start(MinecraftServer server, Consumer<String> report) {
        if (running != null) return "EMC probe already running";
        if (EmcEconomy.lastRun() == null) {
            // Values came from the cache; the probe needs the full model, so solve once (same inputs, same values).
            try {
                EmcEconomy.solve(server.getRecipeManager(), server.registryAccess());
            } catch (Exception e) {
                return "EMC probe could not solve: " + e;
            }
        }
        EmcProbe probe = new EmcProbe(server, report);
        probe.immediate();
        BlockPos base = server.overworld().getSharedSpawnPos().atY(250);
        probe.steps.add(probe.machine("mekanism:enrichment_chamber", probe.recipeInput("mekanism:enriching", Items.REDSTONE), base.offset(0, 0, 0), 1600));
        probe.steps.add(probe.machine("thermal:machine_pulverizer", probe.recipeInput("thermal:pulverizer", Items.IRON_ORE), base.offset(4, 0, 0), 1600));
        // The Nether is ultra-warm: a collector there always sees sun level 16, without waiting on sky light.
        ServerLevel nether = server.getLevel(net.minecraft.world.level.Level.NETHER);
        probe.steps.add(probe.collector(nether != null ? nether : server.overworld(), new BlockPos(0, 120, 0), 2400));
        running = probe;
        return "EMC probe started";
    }

    public static final class Ticker {
        @SubscribeEvent
        public void onTick(TickEvent.ServerTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            EmcProbe probe = running;
            if (probe != null) probe.tick();
        }
    }

    private void tick() {
        try {
            Step step = steps.peek();
            if (step == null) {
                finish();
                return;
            }
            if (step.tick()) steps.poll();
        } catch (RuntimeException | LinkageError e) {
            receipts.add("PROBE_ERROR " + e);
            fail();
            steps.poll();
        }
    }

    private void finish() {
        running = null;
        receipts.add(0, String.format("EMC_PROBE samples=%d failures=%d maxGain=%.9f (%s)", receipts.size(), failures, maxGain, maxGainId));
        try {
            Path dir = server.getServerDirectory().toPath().resolve("auram/emc/probe");
            Files.createDirectories(dir);
            Files.write(dir.resolve("receipts.txt"), receipts, StandardCharsets.UTF_8);
        } catch (IOException e) {
            report.accept("EMC probe could not write receipts: " + e);
        }
        report.accept("EMC probe complete: failures " + failures + ", max gain " + String.format("%.9f", maxGain) + " (" + maxGainId + ")");
    }

    private void fail() {
        failures++;
    }

    private void gain(String kind, String id, double cost, double made, String detail) {
        if (cost <= 0 && made <= 0) return;
        double gain = cost > 0 ? made / cost : Double.POSITIVE_INFINITY;
        if (gain > maxGain) {
            maxGain = gain;
            maxGainId = id;
        }
        boolean bad = gain > STRICT;
        if (bad) fail();
        receipts.add(String.format("%s %s %s cost=%s made=%s gain=%.9f %s", bad ? "FAIL" : "ok", kind, id, units(cost), units(made), gain, detail));
    }

    private static String units(double u) {
        return String.format("%.3f", u / EmcEconomy.precision());
    }

    // ---- values ----------------------------------------------------------------------------------------------------

    private static long value(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        return IEMCProxy.INSTANCE.getValue(stack);
    }

    /** Cheapest priced stack an ingredient accepts, or null when none can be bought. */
    private static ItemStack cheapest(Ingredient ingredient) {
        ItemStack best = null;
        long bestValue = Long.MAX_VALUE;
        for (ItemStack option : ingredient.getItems()) {
            long v = value(option);
            if (v <= 0) continue;
            long total = v * Math.max(1, option.getCount());
            if (total < bestValue) {
                bestValue = total;
                best = option.copy();
            }
        }
        return best;
    }

    /** Units of an economy node: published item values from ProjectE, everything else from the shadow prices. */
    private static double nodeUnits(EconomyRun run, String node) {
        if (EconomyGraph.isItem(node)) {
            Item item = BuiltInRegistries.ITEM.get(new ResourceLocation(node.substring(2)));
            long v = value(new ItemStack(item));
            return v > 0 ? v : Double.POSITIVE_INFINITY;
        }
        Integer n = run.model.graph.find(node);
        if (n == null || run.publisher.shadow == null) return Double.POSITIVE_INFINITY;
        return run.publisher.shadow[n] * EmcEconomy.precision();
    }

    private static double energyUnits(EconomyRun run, String recipeId) {
        if (run == null) return 0;
        double total = 0;
        for (Conversion c : run.model.graph.conversions()) {
            if (!c.id().equals(recipeId)) continue;
            for (Term t : c.inputs()) if (t.node().startsWith("e:")) total += t.amount() * nodeUnits(run, t.node());
            break;
        }
        return total;
    }

    // ---- immediate checks ------------------------------------------------------------------------------------------

    private void immediate() {
        EconomyRun run = EmcEconomy.lastRun();
        long diamond = value(new ItemStack(Items.DIAMOND));
        receipts.add(String.format("REFERENCE precision=%d diamondUnits=%d tie=%.6f coal=%s stone=%s glass_pane=%s display(diamond)=%s display(glass_pane)=%s display(stone)=%s",
                EmcEconomy.precision(), diamond, EmcEconomy.tie(), value(new ItemStack(Items.COAL)), value(new ItemStack(Items.STONE)),
                value(new ItemStack(Items.GLASS_PANE)), Constants.EMC_FORMATTER.format(diamond),
                Constants.EMC_FORMATTER.format(value(new ItemStack(Items.GLASS_PANE))), Constants.EMC_FORMATTER.format(value(new ItemStack(Items.STONE)))));
        syncCheck(run);
        heatCheck(diamond);
        recipeSamples(run);
        if (run != null) modelSamples(run);
    }

    private void syncCheck(EconomyRun run) {
        int checked = 0, mismatched = 0;
        for (var info : EMCMappingHandler.createPacketData()) {
            String id = BuiltInRegistries.ITEM.getKey(info.item()).toString();
            Long expected = run == null ? null : run.values().get("i:" + id);
            checked++;
            if (expected == null || expected != info.emc()) {
                mismatched++;
                if (mismatched <= 10) receipts.add("SYNC_MISMATCH " + id + " packet=" + info.emc() + " economy=" + expected);
            }
        }
        if (mismatched > 0) fail();
        receipts.add("SYNC entries=" + checked + " mismatched=" + mismatched + " mapperOnly=" + EMCMappingHandler.getEmcMapSize());
    }

    private void heatCheck(long diamond) {
        if (diamond <= 0) return;
        for (int heatPerEmc : new int[]{EmcThermals.MK1_HEAT_PER_EMC, EmcThermals.MK2_HEAT_PER_EMC}) {
            EmcThermals thermals = new EmcThermals();
            thermals.addEmc(BigInteger.valueOf(diamond), heatPerEmc);
            long stock = (long) EmcEconomy.STOCK_DIAMOND * heatPerEmc;
            long got = thermals.heatUnits().longValue();
            boolean ok = Math.abs(got - stock) <= 1;
            if (!ok) fail();
            receipts.add(String.format("%s HEAT one diamond at %d heat/EMC: heatTwentieths=%d stock1.0.318=%d", ok ? "ok" : "FAIL", heatPerEmc, got, stock));
        }
    }

    private void recipeSamples(EconomyRun run) {
        Map<String, Integer> perType = new TreeMap<>();
        var access = server.registryAccess();
        for (Recipe<?> recipe : server.getRecipeManager().getRecipes()) {
            if (recipe.isSpecial()) continue;
            String type = String.valueOf(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()));
            if (perType.getOrDefault(type, 0) >= 60) continue;
            try {
                if (recipe instanceof CraftingRecipe crafting) {
                    if (craft(crafting, run)) perType.merge(type, 1, Integer::sum);
                } else if (recipe instanceof AbstractCookingRecipe || recipe instanceof SingleItemRecipe) {
                    if (single(recipe, run)) perType.merge(type, 1, Integer::sum);
                }
            } catch (RuntimeException | LinkageError e) {
                receipts.add("SKIP " + recipe.getId() + " " + e.getClass().getSimpleName());
            }
        }
        receipts.add("ASSEMBLED " + perType);
    }

    private static final class DummyMenu extends AbstractContainerMenu {
        DummyMenu() {
            super(null, -1);
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }
    }

    private boolean craft(CraftingRecipe recipe, EconomyRun run) {
        var grid = new TransientCraftingContainer(new DummyMenu(), 3, 3);
        NonNullList<Ingredient> ingredients = recipe.getIngredients();
        double cost = 0;
        int w = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        for (int i = 0, slot = 0; i < ingredients.size(); i++) {
            Ingredient ingredient = ingredients.get(i);
            int target = recipe instanceof ShapedRecipe ? (i / w) * 3 + (i % w) : slot++;
            if (target >= 9) return false;
            if (ingredient.isEmpty()) continue;
            ItemStack stack = cheapest(ingredient);
            if (stack == null) return false;
            stack.setCount(1);
            grid.setItem(target, stack);
            cost += value(stack);
        }
        if (!recipe.matches(grid, level)) return false;
        ItemStack out = recipe.assemble(grid, server.registryAccess());
        if (out.isEmpty()) return false;
        double made = (double) value(out) * out.getCount();
        for (ItemStack remainder : recipe.getRemainingItems(grid)) made += (double) value(remainder) * remainder.getCount();
        if (made <= 0) return false;
        gain("craft", recipe.getId().toString(), cost + energyUnits(run, recipe.getId().toString()), made, BuiltInRegistries.ITEM.getKey(out.getItem()) + " x" + out.getCount());
        return true;
    }

    private boolean single(Recipe<?> recipe, EconomyRun run) {
        Ingredient ingredient = recipe.getIngredients().isEmpty() ? null : recipe.getIngredients().get(0);
        if (ingredient == null) return false;
        ItemStack input = cheapest(ingredient);
        if (input == null) return false;
        input.setCount(1);
        Container container = new SimpleContainer(input);
        @SuppressWarnings("unchecked") Recipe<Container> r = (Recipe<Container>) recipe;
        if (!r.matches(container, level)) return false;
        ItemStack out = r.assemble(container, server.registryAccess());
        if (out.isEmpty()) return false;
        double made = (double) value(out) * out.getCount();
        if (made <= 0) return false;
        gain("assemble", recipe.getId().toString(), value(input) + energyUnits(run, recipe.getId().toString()), made,
                BuiltInRegistries.ITEM.getKey(out.getItem()) + " x" + out.getCount());
        return true;
    }

    /** Every other adapter family: the modeled conversion priced with ProjectE's live map. */
    private void modelSamples(EconomyRun run) {
        Map<String, Integer> perType = new HashMap<>();
        for (Conversion c : run.model.graph.conversions()) {
            if (c.kind() != Conversion.Kind.RECIPE || run.model.solver.excluded.contains(c.id())) continue;
            if (perType.getOrDefault(c.type(), 0) >= 15) continue;
            double cost = 0, made = 0;
            boolean anyPublished = false;
            StringBuilder detail = new StringBuilder("in:");
            for (Term t : c.inputs()) {
                double v = nodeUnits(run, t.node());
                cost += t.amount() * v;
                detail.append(String.format(" %s x%.4g @%.4g", t.node(), t.amount(), v));
            }
            if (Double.isInfinite(cost)) continue;
            detail.append(" out:");
            for (Term t : c.outputs()) {
                double v = nodeUnits(run, t.node());
                if (Double.isInfinite(v)) continue;
                if (EconomyGraph.isItem(t.node())) anyPublished = true;
                made += t.amount() * v;
                Long published = run.publisher.units.get(t.node());
                detail.append(String.format(" %s x%.4g @%.4g (published %s)", t.node(), t.amount(), v, published));
            }
            if (!anyPublished || made <= 0) continue;
            perType.merge(c.type(), 1, Integer::sum);
            gain("model", c.id() + " [" + c.type() + "]", cost, made, detail.toString());
        }
        receipts.add("MODEL_FAMILIES " + perType.size());
    }

    // ---- in-world runs ---------------------------------------------------------------------------------------------

    private Step machine(String blockId, Item inputItem, BlockPos pos, int maxTicks) {
        return new Step() {
            int ticks;
            long feGiven;
            BlockEntity be;
            boolean started;

            @Override
            public boolean tick() {
                if (!started) {
                    started = true;
                    var block = BuiltInRegistries.BLOCK.get(new ResourceLocation(blockId));
                    if (block == null || block == net.minecraft.world.level.block.Blocks.AIR) {
                        receipts.add("FAIL MACHINE " + blockId + " missing");
                        fail();
                        return true;
                    }
                    level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
                    level.setBlock(pos, block.defaultBlockState(), 3);
                    be = level.getBlockEntity(pos);
                    IItemHandler items = be == null ? null : be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
                    if (items == null) {
                        receipts.add("FAIL MACHINE " + blockId + " no item handler");
                        fail();
                        return true;
                    }
                    ItemStack rest = new ItemStack(inputItem);
                    for (int s = 0; s < items.getSlots() && !rest.isEmpty(); s++) rest = items.insertItem(s, rest, false);
                    if (!rest.isEmpty()) {
                        receipts.add("FAIL MACHINE " + blockId + " refused input");
                        fail();
                        return true;
                    }
                    return false;
                }
                IEnergyStorage energy = be.getCapability(ForgeCapabilities.ENERGY, null).orElse(null);
                if (energy != null) feGiven += energy.receiveEnergy(Math.max(0, energy.getMaxEnergyStored() - energy.getEnergyStored()), false);
                IItemHandler items = be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
                List<ItemStack> outputs = new ArrayList<>();
                boolean inputLeft = false;
                for (int s = 0; s < items.getSlots(); s++) {
                    ItemStack st = items.getStackInSlot(s);
                    if (st.isEmpty()) continue;
                    if (st.is(inputItem)) inputLeft = true;
                    else outputs.add(st.copy());
                }
                ticks++;
                if ((!inputLeft && !outputs.isEmpty() && outputs.stream().noneMatch(o -> value(o) == 0 && o.getItem() != inputItem)) || ticks >= maxTicks) {
                    long stored = energy == null ? 0 : energy.getEnergyStored();
                    long feUsed = feGiven - stored;
                    EconomyRun run = EmcEconomy.lastRun();
                    double feUnits = run == null ? 0 : nodeUnits(run, EconomyGraph.FE);
                    double made = 0;
                    StringBuilder out = new StringBuilder();
                    for (ItemStack o : outputs) {
                        made += (double) value(o) * o.getCount();
                        out.append(BuiltInRegistries.ITEM.getKey(o.getItem())).append(" x").append(o.getCount()).append(' ');
                    }
                    if (outputs.isEmpty() || inputLeft) {
                        receipts.add("FAIL MACHINE " + blockId + " did not finish in " + ticks + " ticks (fe " + feUsed + ")");
                        fail();
                    } else {
                        gain("machine", blockId, value(new ItemStack(inputItem)) + feUsed * feUnits, made,
                                "ticks=" + ticks + " fe=" + feUsed + " feUnits=" + String.format("%.6f", feUnits) + " out=" + out);
                    }
                    level.removeBlock(pos, false);
                    level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                    return true;
                }
                return false;
            }
        };
    }

    /** The first priced item a loaded recipe of this type takes as its first input. */
    private Item recipeInput(String type, Item fallback) {
        for (Recipe<?> recipe : server.getRecipeManager().getRecipes()) {
            if (!type.equals(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()) + "")) continue;
            for (Ingredient ingredient : recipe.getIngredients()) {
                for (ItemStack stack : ingredient.getItems()) if (value(stack) > 0) return stack.getItem();
                break;
            }
        }
        receipts.add("NOTE no priced " + type + " input; using " + BuiltInRegistries.ITEM.getKey(fallback));
        return fallback;
    }

    private Step collector(ServerLevel level, BlockPos pos, int duration) {
        return new Step() {
            int ticks;
            CollectorMK1BlockEntity be;

            @Override
            public boolean tick() {
                if (be == null) {
                    level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
                    level.setDayTime(6000);
                    level.setWeatherParameters(6000, 0, false, false);
                    level.setBlock(pos, BuiltInRegistries.BLOCK.get(new ResourceLocation("projecte", "collector_mk1")).defaultBlockState(), 3);
                    be = (CollectorMK1BlockEntity) level.getBlockEntity(pos);
                    return false;
                }
                ticks++;
                if (ticks < duration) return false;
                long stored = be.getStoredEmc();
                int sun = be.getSunLevel();
                long diamond = value(new ItemStack(Items.DIAMOND));
                double diamonds = diamond > 0 ? stored / (double) diamond : 0;
                double stock = 4 * EmcEconomy.collectorGlobal() * sun / 320.0 * duration / EmcEconomy.STOCK_DIAMOND;
                boolean ok = sun > 0 && Math.abs(diamonds - stock) <= Math.max(1.5 / Math.max(1, diamond), stock * 0.02);
                if (!ok) fail();
                receipts.add(String.format("%s COLLECTOR mk1 ticks=%d sun=%d storedUnits=%d diamonds=%.9f stock1.0.318Diamonds=%.9f heatTwentieths=%s",
                        ok ? "ok" : "FAIL", duration, sun, stored, diamonds, stock,
                        ((art.arcane.auram.compat.projecte.ThermalEmcMachine) be).auram$machineHeat().thermals().heatUnits()));
                level.removeBlock(pos, false);
                level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                return true;
            }
        };
    }
}
