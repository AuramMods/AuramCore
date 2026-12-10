package art.arcane.auram.emc.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The small curated hints file: base unit, dimension tiers, renewability, mob and chest units, the boss
 * list, pins and the publish blacklist. Built-in defaults ship in the jar; a pack copy overrides any key.
 */
public final class HintConfig {
    public final JsonObject json;
    public final long precision;
    public final double baseUnit;
    public final Map<String, Double> dimensionTiers = new LinkedHashMap<>();
    public final double defaultTier;
    public final double minimumSolidPerChunk;
    public final Set<String> ignoredDimensions = new HashSet<>();
    public final Set<String> fillerBlocks = new HashSet<>();
    public final List<String> renewableBlockTags = new ArrayList<>();
    public final double renewableFactor;
    /**
     * Searching the surface for a block: the cost, in reference-block digs, of scanning one column of open ground.
     * A block covering every column costs one dig plus this; a block on one column in 64 costs one dig plus 64 x this.
     */
    public final double surfaceScan;
    /** A block takes the surface route only when at least this share of it lies on the open surface (not ores). */
    public final double surfaceShare;
    public final Map<String, Double> pins = new LinkedHashMap<>();
    public final Set<String> unpublished = new HashSet<>();
    public final List<Pattern> unpublishedPatterns = new ArrayList<>();
    /** Recipes left out of pricing because they swap values instead of making things (matched on id or type). */
    public final List<Pattern> exchangeRecipes = new ArrayList<>();
    /** Recipe types that mine an infinite world source (ore veins, void miners, spawners): free generation. */
    public final List<Pattern> generatorTypes = new ArrayList<>();
    public final JsonObject energy;
    public final JsonObject mobs;
    public final JsonObject chests;
    public final JsonObject bossItems;
    public final JsonObject enchanting;
    /** Machine time: {@code defaultTicks} for machine recipes that state none, {@code manualTypes} patterns charged nothing. */
    public final double machineTicks;
    public final List<Pattern> manualTypes = new ArrayList<>();
    /** Furnace burn tick = coal's gathering value (ore rarity, not its solved price) / 1600 × this. */
    public final double energyAnchor;
    /**
     * How a burn tick is priced: {@code cheapestFuel} (the solver's cheapest fuel per tick, so no fuel burns for more
     * than it costs) or {@code gatheredCoal} (coal mined by hand / 1600 x coalAnchor; cheaper fuels then gain).
     */
    public final String energyPrice;

    public HintConfig(JsonObject json) {
        this.json = json;
        precision = json.has("precision") ? json.get("precision").getAsLong() : 1000;
        baseUnit = num(json, "baseUnit", 0.01);
        if (json.has("dimensionTiers")) for (var e : json.getAsJsonObject("dimensionTiers").entrySet()) dimensionTiers.put(e.getKey(), e.getValue().getAsDouble());
        defaultTier = num(json, "defaultTier", 2);
        minimumSolidPerChunk = num(json, "minimumSolidPerChunk", 2000);
        strings(json, "ignoredDimensions").forEach(ignoredDimensions::add);
        strings(json, "fillerBlocks").forEach(fillerBlocks::add);
        renewableBlockTags.addAll(strings(json, "renewableBlockTags"));
        renewableFactor = num(json, "renewableFactor", 0.5);
        surfaceScan = num(json, "surfaceScan", 1 / 16.0);
        surfaceShare = num(json, "surfaceShare", 0.15);
        if (json.has("pins")) for (var e : json.getAsJsonObject("pins").entrySet()) pins.put(e.getKey(), e.getValue().getAsDouble());
        strings(json, "unpublished").forEach(unpublished::add);
        for (String p : strings(json, "unpublishedPatterns")) unpublishedPatterns.add(Pattern.compile(p));
        for (String p : strings(json, "exchangeRecipes")) exchangeRecipes.add(Pattern.compile(p));
        for (String p : strings(json, "generatorTypes")) generatorTypes.add(Pattern.compile(p));
        energy = obj(json, "energy");
        mobs = obj(json, "mobs");
        chests = obj(json, "chests");
        bossItems = obj(json, "bossItems");
        enchanting = obj(json, "enchanting");
        JsonObject time = obj(json, "time");
        machineTicks = num(time, "defaultTicks", 100);
        for (String p : strings(time, "manualTypes")) manualTypes.add(Pattern.compile(p));
        energyAnchor = num(energy, "coalAnchor", 1);
        energyPrice = str(energy, "price", "gatheredCoal");
    }

    public double tier(String dimension) {
        return dimensionTiers.getOrDefault(dimension, defaultTier);
    }

    public boolean manual(String type) {
        for (Pattern p : manualTypes) if (p.matcher(type).find()) return true;
        return false;
    }

    public boolean generatorType(String type) {
        for (Pattern p : generatorTypes) if (p.matcher(type).find()) return true;
        return false;
    }

    public boolean exchange(String recipeId, String type) {
        for (Pattern p : exchangeRecipes) if (p.matcher(recipeId).find() || p.matcher("type:" + type).find()) return true;
        return false;
    }

    public boolean publishable(String itemId) {
        if (unpublished.contains(itemId)) return false;
        for (Pattern p : unpublishedPatterns) if (p.matcher(itemId).find()) return false;
        return true;
    }

    /** Built-in defaults merged key by key with the pack file, when it exists. */
    public static HintConfig load(Path packFile) throws IOException {
        JsonObject merged;
        try (InputStream in = HintConfig.class.getResourceAsStream("/auram/emc/hints.json")) {
            merged = in == null ? new JsonObject() : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        if (packFile != null && Files.exists(packFile)) {
            JsonObject pack = JsonParser.parseString(Files.readString(packFile, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : pack.entrySet()) merged.add(e.getKey(), e.getValue());
        }
        return new HintConfig(merged);
    }

    public static String str(JsonObject o, String key, String fallback) {
        return o != null && o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : fallback;
    }

    public static double num(JsonObject o, String key, double fallback) {
        return o != null && o.has(key) ? o.get(key).getAsDouble() : fallback;
    }

    private static JsonObject obj(JsonObject o, String key) {
        return o.has(key) ? o.getAsJsonObject(key) : new JsonObject();
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        if (o.has(key)) for (JsonElement e : (JsonArray) o.get(key)) out.add(e.getAsString());
        return out;
    }
}
