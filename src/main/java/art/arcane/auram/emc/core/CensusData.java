package art.arcane.auram.emc.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The baked gathering data written by {@code /auram emc census}. Every file is optional: a missing file
 * only removes the hints it would have produced, and the report says so.
 */
public final class CensusData {
    /**
     * @param surface per block, how many lie on the open surface (the first solid block under open air in each
     *                column and the same block beneath it, a few deep); empty in a census taken before it was recorded
     */
    public record Dimension(int chunks, Map<String, Long> counts, Map<String, Long> surface) {
        public Dimension(int chunks, Map<String, Long> counts) {
            this(chunks, counts, Map.of());
        }
    }

    public record Variant(String tool, Map<String, Double> drops) {
    }

    public record BlockDrops(String block, String item, List<Variant> variants, double hardness) {
    }

    public record Mob(String id, String category, double health, double attack, double armor,
                      Map<String, Double> spawnShare, Map<String, Double> drops, String lootError) {
    }

    public record Chest(String table, Map<String, Double> items) {
    }

    public record Enchant(String id, int weight, int minLevel, int maxLevel, boolean treasure, boolean discoverable,
                          List<int[]> costs, List<String> incompatible) {
    }

    public final Map<String, Dimension> worldgen = new TreeMap<>();
    public final List<BlockDrops> blocks = new ArrayList<>();
    public final List<Mob> mobs = new ArrayList<>();
    public final List<Chest> chests = new ArrayList<>();
    public final List<Enchant> enchantments = new ArrayList<>();
    /** item to [nutrition, saturation modifier] */
    public final Map<String, double[]> foods = new TreeMap<>();
    public final List<String[]> transmutations = new ArrayList<>();
    public JsonObject energy = new JsonObject();
    public final List<String> missing = new ArrayList<>();

    public static CensusData load(Path dir) throws IOException {
        CensusData data = new CensusData();
        if (dir == null) return data;
        Path worldgen = dir.resolve("worldgen.json");
        if (Files.exists(worldgen)) {
            JsonObject root = parse(worldgen);
            for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                JsonObject d = e.getValue().getAsJsonObject();
                Map<String, Long> counts = new LinkedHashMap<>();
                for (var c : d.getAsJsonObject("counts").entrySet()) counts.put(c.getKey(), c.getValue().getAsLong());
                Map<String, Long> surface = new LinkedHashMap<>();
                if (d.has("surface")) for (var c : d.getAsJsonObject("surface").entrySet()) surface.put(c.getKey(), c.getValue().getAsLong());
                data.worldgen.put(e.getKey(), new Dimension(d.get("chunks").getAsInt(), counts, surface));
            }
        } else data.missing.add("worldgen.json");
        lines(dir.resolve("block-drops.jsonl"), data, o -> {
            List<Variant> variants = new ArrayList<>();
            for (JsonElement v : o.getAsJsonArray("variants")) {
                JsonObject vo = v.getAsJsonObject();
                variants.add(new Variant(vo.get("tool").getAsString(), doubles(vo.getAsJsonObject("drops"))));
            }
            data.blocks.add(new BlockDrops(o.get("block").getAsString(), o.has("item") ? o.get("item").getAsString() : null, variants,
                    o.has("hardness") ? o.get("hardness").getAsDouble() : 0));
        });
        lines(dir.resolve("entities.jsonl"), data, o -> data.mobs.add(new Mob(o.get("id").getAsString(), o.get("category").getAsString(),
                HintConfig.num(o, "health", 0), HintConfig.num(o, "attack", 0), HintConfig.num(o, "armor", 0),
                o.has("spawnShare") ? doubles(o.getAsJsonObject("spawnShare")) : Map.of(),
                o.has("drops") ? doubles(o.getAsJsonObject("drops")) : null, o.has("lootError") ? o.get("lootError").getAsString() : null)));
        lines(dir.resolve("chests.jsonl"), data, o -> data.chests.add(new Chest(o.get("table").getAsString(), doubles(o.getAsJsonObject("items")))));
        Path enchantments = dir.resolve("enchantments.json");
        if (Files.exists(enchantments)) {
            for (JsonElement e : JsonParser.parseString(Files.readString(enchantments, StandardCharsets.UTF_8)).getAsJsonArray()) {
                JsonObject o = e.getAsJsonObject();
                List<int[]> costs = new ArrayList<>();
                for (JsonElement c : o.getAsJsonArray("costs")) costs.add(new int[]{c.getAsJsonArray().get(0).getAsInt(), c.getAsJsonArray().get(1).getAsInt()});
                List<String> incompatible = new ArrayList<>();
                if (o.has("incompatible")) for (JsonElement i : o.getAsJsonArray("incompatible")) incompatible.add(i.getAsString());
                data.enchantments.add(new Enchant(o.get("id").getAsString(), o.get("weight").getAsInt(), o.get("minLevel").getAsInt(),
                        o.get("maxLevel").getAsInt(), o.get("treasure").getAsBoolean(), o.get("discoverable").getAsBoolean(), costs, incompatible));
            }
        } else data.missing.add("enchantments.json");
        Path foods = dir.resolve("foods.json");
        if (Files.exists(foods)) {
            for (var e : parse(foods).entrySet()) {
                JsonArray f = e.getValue().getAsJsonArray();
                data.foods.put(e.getKey(), new double[]{f.get(0).getAsDouble(), f.get(1).getAsDouble()});
            }
        } else data.missing.add("foods.json");
        Path transmutations = dir.resolve("transmutations.json");
        if (Files.exists(transmutations)) {
            for (JsonElement e : JsonParser.parseString(Files.readString(transmutations, StandardCharsets.UTF_8)).getAsJsonArray()) {
                JsonObject o = e.getAsJsonObject();
                data.transmutations.add(new String[]{o.get("origin").getAsString(), o.get("result").getAsString(), o.has("alt") ? o.get("alt").getAsString() : null});
            }
        } else data.missing.add("transmutations.json");
        Path energy = dir.resolve("energy.json");
        if (Files.exists(energy)) data.energy = parse(energy);
        else data.missing.add("energy.json");
        return data;
    }

    private interface Row {
        void accept(JsonObject o);
    }

    private static void lines(Path file, CensusData data, Row row) throws IOException {
        if (!Files.exists(file)) {
            data.missing.add(file.getFileName().toString());
            return;
        }
        try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = in.readLine()) != null) if (!line.isBlank()) row.accept(JsonParser.parseString(line).getAsJsonObject());
        }
    }

    private static JsonObject parse(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static Map<String, Double> doubles(JsonObject o) {
        Map<String, Double> out = new TreeMap<>();
        for (var e : o.entrySet()) out.put(e.getKey(), e.getValue().getAsDouble());
        return out;
    }
}
