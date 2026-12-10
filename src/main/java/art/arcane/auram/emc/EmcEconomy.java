package art.arcane.auram.emc;

import art.arcane.auram.AuramConfig;
import art.arcane.auram.emc.core.CensusData;
import art.arcane.auram.emc.core.DumpLoader;
import art.arcane.auram.emc.core.EconomyRun;
import art.arcane.auram.emc.core.HintConfig;
import art.arcane.auram.emc.core.RegistryIndex;
import art.arcane.auram.emc.extract.RecipeDump;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import moze_intel.projecte.emc.EMCMappingHandler;
import moze_intel.projecte.api.ItemInfo;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;

/**
 * Live state of the computed EMC economy on either side: the precision scale, the diamond tie ratio that
 * scales ProjectE's fixed amounts, and enchantment prices. The server solves; clients receive what they
 * need through the ProjectE value sync and {@link EmcEconomyNetwork}.
 */
public final class EmcEconomy {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** ProjectE's stock diamond value: fixed amounts were balanced against it. */
    public static final double STOCK_DIAMOND = 8192;

    private static volatile long precision = -1;
    /** enchantment id to internal units per level (index level - 1), from the latest solve or sync */
    private static volatile Map<String, long[]> enchantUnits = Map.of();
    private static volatile EconomyRun lastRun;

    private EmcEconomy() {
    }

    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get().resolve("auram/emc");
    }

    /** Internal units per displayed EMC. */
    public static long precision() {
        long p = precision;
        if (p > 0) return p;
        try {
            p = HintConfig.load(configDir().resolve("hints.json")).precision;
        } catch (Exception e) {
            p = 1000;
        }
        precision = Math.max(1, p);
        return precision;
    }

    public static void setPrecision(long value) {
        if (value > 0) precision = value;
    }

    /**
     * Internal units per stock ProjectE EMC: the computed diamond's units / 8192. Reads the value ProjectE
     * holds, which the server mapped and the client received, so both sides agree.
     */
    public static double tie() {
        long diamond = 0;
        try {
            diamond = EMCMappingHandler.getStoredEmcValue(ItemInfo.fromItem(Items.DIAMOND));
        } catch (RuntimeException | LinkageError ignored) {
        }
        return diamond > 0 ? diamond / STOCK_DIAMOND : precision();
    }

    public static double scaled(long stockAmount, DoubleSupplier multiplier) {
        return stockAmount * tie() * multiplier(multiplier);
    }

    public static long scaledLong(long stockAmount, DoubleSupplier multiplier) {
        double v = scaled(stockAmount, multiplier);
        if (v >= Long.MAX_VALUE) return Long.MAX_VALUE;
        return stockAmount > 0 ? Math.max(1, Math.round(v)) : 0;
    }

    /** Reads a synced server config value; before configs load, the default applies. */
    public static double multiplier(DoubleSupplier supplier) {
        try {
            return supplier.getAsDouble();
        } catch (IllegalStateException | NullPointerException e) {
            return 1.0;
        }
    }

    public static double collectorGlobal() {
        try {
            return AuramConfig.SERVER.collectorMultiplier.get();
        } catch (IllegalStateException e) {
            return 0.5;
        }
    }

    public static double heatScale() {
        return multiplier(() -> AuramConfig.SERVER.heatMultiplier.get()) / tie();
    }

    // ---- enchantments ----------------------------------------------------------------------------------------------

    public static long enchantmentUnits(String id, int level) {
        long[] v = enchantUnits.get(id);
        if (v == null || v.length == 0) return 0;
        return v[Math.max(0, Math.min(v.length - 1, level - 1))];
    }

    public static Map<String, long[]> enchantmentTable() {
        return enchantUnits;
    }

    public static void setEnchantmentTable(Map<String, long[]> table) {
        enchantUnits = Map.copyOf(table);
    }

    public static EconomyRun lastRun() {
        return lastRun;
    }

    // ---- solve -----------------------------------------------------------------------------------------------------

    /**
     * Runs the whole economy against the live recipes and registries. Missing census files, unknown recipe
     * types or a failing adapter are reported, never fatal.
     */
    public static EconomyRun solve(RecipeManager recipes, RegistryAccess access) throws Exception {
        long start = System.nanoTime();
        List<JsonObject> items = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) items.add(RecipeDump.itemRow(item));
        RegistryIndex registry = DumpLoader.registry(items, RecipeDump.itemTags(access), RecipeDump.registries(access));
        Path dir = configDir();
        HintConfig config = HintConfig.load(dir.resolve("hints.json"));
        setPrecision(config.precision);
        CensusData census = CensusData.load(dir.resolve("census"));
        EconomyRun run = new EconomyRun(registry, census, config).run(sink -> {
            for (Recipe<?> recipe : recipes.getRecipes()) {
                try {
                    sink.accept(DumpLoader.record(RecipeDump.recipeRow(recipe, access)));
                } catch (RuntimeException | LinkageError e) {
                    LOGGER.debug("EMC economy skipped recipe {}: {}", recipe.getId(), e.toString());
                }
            }
        });
        Map<String, long[]> table = new HashMap<>();
        run.enchants.values.forEach((id, levels) -> {
            // indexed by level - 1; levels below the enchantment's minimum stay 0
            int min = Math.max(1, run.enchants.minLevel(id));
            long[] u = new long[levels.length + min - 1];
            for (int i = 0; i < levels.length; i++) u[i + min - 1] = Double.isFinite(levels[i]) ? (long) Math.floor(levels[i] * config.precision) : 0;
            table.put(id, u);
        });
        setEnchantmentTable(table);
        lastRun = run;
        try {
            run.writeReport(dir.resolve("report"));
        } catch (Exception e) {
            LOGGER.warn("Could not write the EMC economy report", e);
        }
        LOGGER.info("Auram EMC economy: {} items priced of {} obtainable ({}%), {} strict exploits, {} dupe cycles; solve {} ms, total {} ms",
                run.audit.priced, run.audit.obtainable, String.format("%.1f", run.audit.coverage() * 100), run.audit.exploits.size(),
                run.model.solver.dupeReports.size(), run.model.solveMillis, (System.nanoTime() - start) / 1_000_000);
        return run;
    }
}
