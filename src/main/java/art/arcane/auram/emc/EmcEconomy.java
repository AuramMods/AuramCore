package art.arcane.auram.emc;

import art.arcane.auram.AuramConfig;
import art.arcane.auram.emc.capture.RecipeJsonStore;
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

import art.arcane.auram.emc.core.RecipeRecord;
import com.google.gson.JsonParser;
import net.minecraftforge.fml.ModList;

import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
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

    /** Bump when the solver or publisher changes in a way the AuramCore version alone would not show. */
    private static final int CACHE_FORMAT = 1;
    /** -Dauram.emc.debugRows=true writes the canonical recipe rows next to the cache, to diff fingerprints. */
    private static final List<String> DEBUG_ROWS = Boolean.getBoolean("auram.emc.debugRows") ? new ArrayList<>() : null;

    /**
     * Item values for ProjectE: read from the cache when nothing the solve reads has changed (recipes, items, tags,
     * hints, census, AuramCore version), otherwise solved and cached. A broken or stale cache only means a re-solve.
     */
    public static Map<String, Long> values(RecipeManager recipes, RegistryAccess access) throws Exception {
        long start = System.nanoTime();
        Inputs inputs = inputs(recipes, access);
        Path cache = configDir().resolve("cache/economy.json.gz");
        try {
            Map<String, Long> cached = readCache(cache, inputs.fingerprint);
            if (cached != null) {
                LOGGER.info("Auram EMC economy: {} values from cache (fingerprint {}) in {} ms; delete {} to force a re-solve",
                        cached.size(), inputs.fingerprint.substring(0, 12), (System.nanoTime() - start) / 1_000_000, cache);
                return cached;
            }
        } catch (Exception e) {
            LOGGER.warn("EMC economy cache unreadable; solving: {}", e.toString());
        }
        EconomyRun run = solve(inputs, start);
        try {
            writeCache(cache, inputs.fingerprint, run.values());
        } catch (Exception e) {
            LOGGER.warn("Could not write the EMC economy cache", e);
        }
        return run.values();
    }

    /** Solves now, ignoring the cache (commands and the probe need the full model). */
    public static EconomyRun solve(RecipeManager recipes, RegistryAccess access) throws Exception {
        long start = System.nanoTime();
        return solve(inputs(recipes, access), start);
    }

    private record Inputs(RegistryIndex registry, HintConfig config, CensusData census, List<RecipeRecord> records, String fingerprint) {
    }

    private static Inputs inputs(RecipeManager recipes, RegistryAccess access) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        digest.update(("format " + CACHE_FORMAT + " auram " + ModList.get().getModContainerById("auram")
                .map(c -> c.getModInfo().getVersion().toString()).orElse("?") + "\n").getBytes(StandardCharsets.UTF_8));
        // Tags and registries come out of hash maps keyed by identity-hashed objects, so their order changes between
        // starts. Canonical order makes the fingerprint stable and the solve independent of it.
        List<JsonObject> items = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) items.add(canon(RecipeDump.itemRow(item)).getAsJsonObject());
        items.sort(java.util.Comparator.comparing(JsonObject::toString));
        JsonObject tags = canon(RecipeDump.itemTags(access)).getAsJsonObject();
        JsonObject registries = canon(RecipeDump.registries(access)).getAsJsonObject();
        StringBuilder parts = new StringBuilder();
        for (JsonObject item : items) digest.update(item.toString().getBytes(StandardCharsets.UTF_8));
        parts.append("items=").append(Integer.toHexString(items.toString().hashCode()));
        digest.update(tags.toString().getBytes(StandardCharsets.UTF_8));
        parts.append(" tags=").append(Integer.toHexString(tags.toString().hashCode()));
        digest.update(registries.toString().getBytes(StandardCharsets.UTF_8));
        parts.append(" registries=").append(Integer.toHexString(registries.toString().hashCode()));
        RegistryIndex registry = DumpLoader.registry(items, tags, registries);
        Path dir = configDir();
        Path hints = dir.resolve("hints.json");
        if (Files.isRegularFile(hints)) digest.update(Files.readAllBytes(hints));
        HintConfig config = HintConfig.load(hints);
        setPrecision(config.precision);
        Path censusDir = dir.resolve("census");
        if (Files.isDirectory(censusDir)) {
            try (var files = Files.list(censusDir)) {
                for (Path f : files.sorted().toList()) {
                    digest.update(f.getFileName().toString().getBytes(StandardCharsets.UTF_8));
                    digest.update(Files.readAllBytes(f));
                }
            }
        }
        CensusData census = CensusData.load(censusDir);
        // Recipe order follows datapack loading, which varies between starts; cycle cuts depend on order, so
        // sort to give every start the same prices.
        List<Recipe<?>> sorted = new ArrayList<>(recipes.getRecipes());
        var captured = RecipeJsonStore.snapshot();
        sorted.sort(java.util.Comparator.comparing(r -> r.getId().toString()));
        List<RecipeRecord> records = new ArrayList<>(sorted.size());
        int recipeHash = 0;
        for (Recipe<?> recipe : sorted) {
            try {
                JsonObject row = RecipeDump.recipeRow(recipe, access, captured);
                // Tag-expanded ingredient lists follow tag order; the recipe JSON itself keeps its order (some
                // schemas pair lists by position).
                if (row.has("ingredients")) for (var ing : row.getAsJsonArray("ingredients")) {
                    JsonObject o = ing.getAsJsonObject();
                    if (o.has("items")) o.add("items", canon(o.get("items")));
                }
                String stable = stableRow(row);
                digest.update(stable.getBytes(StandardCharsets.UTF_8));
                recipeHash = recipeHash * 31 + stable.hashCode();
                if (DEBUG_ROWS != null) DEBUG_ROWS.add(stable);
                records.add(DumpLoader.record(row));
            } catch (RuntimeException | LinkageError e) {
                LOGGER.debug("EMC economy skipped recipe {}: {}", recipe.getId(), e.toString());
            }
        }
        parts.append(" recipes=").append(Integer.toHexString(recipeHash)).append(" n=").append(records.size());
        LOGGER.info("EMC economy inputs: {}", parts);
        if (DEBUG_ROWS != null) {
            Files.createDirectories(configDir().resolve("cache"));
            Files.write(configDir().resolve("cache/rows-" + System.currentTimeMillis() + ".txt"), DEBUG_ROWS, StandardCharsets.UTF_8);
            DEBUG_ROWS.clear();
        }
        return new Inputs(registry, config, census, records, HexFormat.of().formatHex(digest.digest()));
    }

    /**
     * A recipe row without the parts that change between starts but carry no price: display NBT on a result (Quark
     * rune smithing shows a random enchanted item) and exception text (identity hashes).
     */
    private static String stableRow(JsonObject row) {
        if (!row.has("json") && !row.has("result")) return ""; // nothing to price; some of these come and go per start
        JsonObject copy = row.deepCopy();
        copy.remove("genericError");
        if (copy.has("json")) {
            // The source JSON defines the recipe. What the live object reports can depend on when its tag result was
            // first resolved (Cucumber's shaped_tag sometimes reports no result), so leave those parts out.
            copy.remove("result");
            copy.remove("special");
            copy.remove("generic");
        } else if (copy.get("result").isJsonObject()) {
            copy.getAsJsonObject("result").remove("nbt");
        }
        return copy.toString();
    }

    /** Objects with sorted keys and lists of plain values sorted; lists of objects keep their (positional) order. */
    static com.google.gson.JsonElement canon(com.google.gson.JsonElement e) {
        if (e == null || e.isJsonNull() || e.isJsonPrimitive()) return e;
        if (e.isJsonObject()) {
            JsonObject out = new JsonObject();
            e.getAsJsonObject().entrySet().stream().sorted(Map.Entry.comparingByKey())
                    .forEach(entry -> out.add(entry.getKey(), canon(entry.getValue())));
            return out;
        }
        var arr = e.getAsJsonArray();
        List<com.google.gson.JsonElement> list = new ArrayList<>();
        boolean plain = true;
        for (var x : arr) {
            list.add(canon(x));
            plain &= x.isJsonPrimitive();
        }
        if (plain) list.sort(java.util.Comparator.comparing(com.google.gson.JsonElement::toString));
        var out = new com.google.gson.JsonArray();
        list.forEach(out::add);
        return out;
    }

    private static EconomyRun solve(Inputs inputs, long start) throws Exception {
        HintConfig config = inputs.config;
        EconomyRun run = new EconomyRun(inputs.registry, inputs.census, config).run(sink -> inputs.records.forEach(sink));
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
            run.writeReport(configDir().resolve("report"));
        } catch (Exception e) {
            LOGGER.warn("Could not write the EMC economy report", e);
        }
        LOGGER.info("Auram EMC economy: {} items priced of {} obtainable ({}%), {} strict exploits, {} dupe cycles; solve {} ms, total {} ms",
                run.audit.priced, run.audit.obtainable, String.format("%.1f", run.audit.coverage() * 100), run.audit.exploits.size(),
                run.model.solver.dupeReports.size(), run.model.solveMillis, (System.nanoTime() - start) / 1_000_000);
        return run;
    }

    private static Map<String, Long> readCache(Path file, String fingerprint) throws Exception {
        if (!Files.isRegularFile(file)) return null;
        JsonObject o;
        try (var in = new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8)) {
            o = JsonParser.parseReader(in).getAsJsonObject();
        }
        if (!fingerprint.equals(o.get("fingerprint").getAsString())) return null;
        Map<String, Long> values = new java.util.TreeMap<>();
        o.getAsJsonObject("values").entrySet().forEach(e -> values.put(e.getKey(), e.getValue().getAsLong()));
        Map<String, long[]> table = new HashMap<>();
        o.getAsJsonObject("enchantments").entrySet().forEach(e -> {
            var arr = e.getValue().getAsJsonArray();
            long[] u = new long[arr.size()];
            for (int i = 0; i < u.length; i++) u[i] = arr.get(i).getAsLong();
            table.put(e.getKey(), u);
        });
        setEnchantmentTable(table);
        return values;
    }

    private static void writeCache(Path file, String fingerprint, Map<String, Long> values) throws Exception {
        JsonObject o = new JsonObject();
        o.addProperty("fingerprint", fingerprint);
        o.addProperty("precision", precision());
        JsonObject v = new JsonObject();
        values.forEach(v::addProperty);
        o.add("values", v);
        JsonObject e = new JsonObject();
        enchantmentTable().forEach((id, units) -> {
            var arr = new com.google.gson.JsonArray();
            for (long u : units) arr.add(u);
            e.add(id, arr);
        });
        o.add("enchantments", e);
        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try (var out = new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(tmp)), StandardCharsets.UTF_8)) {
            out.write(o.toString());
        }
        Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
    }
}
