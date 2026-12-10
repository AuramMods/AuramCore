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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Reads a {@code /auram emc dump} directory back into reader inputs, for offline solving and tests. */
public final class DumpLoader {
    private DumpLoader() {
    }

    public static RegistryIndex registry(Path dir) throws IOException {
        List<JsonObject> items = new ArrayList<>();
        try (BufferedReader in = Files.newBufferedReader(dir.resolve("items.jsonl"), StandardCharsets.UTF_8)) {
            String line;
            while ((line = in.readLine()) != null) items.add(JsonParser.parseString(line).getAsJsonObject());
        }
        JsonObject tags = JsonParser.parseString(Files.readString(dir.resolve("item-tags.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        Path registries = dir.resolve("registries.json");
        JsonObject all = Files.exists(registries) ? JsonParser.parseString(Files.readString(registries, StandardCharsets.UTF_8)).getAsJsonObject() : new JsonObject();
        return registry(items, tags, all);
    }

    /** Builds the index from the same rows {@code /auram emc dump} writes, so live and offline runs agree. */
    public static RegistryIndex registry(Iterable<JsonObject> items, JsonObject itemTags, JsonObject registries) {
        RegistryIndex index = new RegistryIndex();
        for (JsonObject o : items) {
            String id = o.get("id").getAsString();
            index.items.add(id);
            if (o.has("burn")) index.burnTicks.put(id, o.get("burn").getAsInt());
            if (o.has("remainder")) index.remainders.put(id, o.get("remainder").getAsString());
            if (o.has("bucketFluid")) index.bucketFluids.put(id, o.get("bucketFluid").getAsString());
            if (o.has("block")) index.blockItems.put(o.get("block").getAsString(), id);
            if (o.has("durability")) index.damageable.add(id);
        }
        for (Map.Entry<String, JsonElement> e : itemTags.entrySet()) index.itemTags.put(e.getKey(), strings(e.getValue().getAsJsonArray()));
        for (Map.Entry<String, JsonElement> e : registries.entrySet()) {
            JsonObject reg = e.getValue().getAsJsonObject();
            List<String> entries = strings(reg.getAsJsonArray("entries"));
            Map<String, List<String>> regTags = new java.util.HashMap<>();
            for (Map.Entry<String, JsonElement> t : reg.getAsJsonObject("tags").entrySet()) regTags.put(t.getKey(), strings(t.getValue().getAsJsonArray()));
            String name = e.getKey();
            if (name.equals("minecraft:block")) {
                index.blockTags.putAll(regTags);
            } else if (name.equals("minecraft:fluid")) {
                index.fluids.addAll(entries);
                index.fluidTags.putAll(regTags);
            } else if (name.startsWith("mekanism:") && List.of("gas", "infuse_type", "pigment", "slurry").contains(name.substring(9))) {
                String kind = name.substring(9);
                index.chemicals.put(kind, new HashSet<>(entries));
                index.chemicalTags.put(kind, regTags);
            }
        }
        return index;
    }

    public static void recipes(Path dir, Consumer<RecipeRecord> sink) throws IOException {
        try (BufferedReader in = Files.newBufferedReader(dir.resolve("recipes.jsonl"), StandardCharsets.UTF_8)) {
            String line;
            while ((line = in.readLine()) != null) sink.accept(record(JsonParser.parseString(line).getAsJsonObject()));
        }
    }

    public static RecipeRecord record(JsonObject o) {
        List<List<String>> inputs = new ArrayList<>();
        for (JsonElement ing : o.getAsJsonArray("ingredients")) inputs.add(strings(ing.getAsJsonObject().getAsJsonArray("items")));
        String result = null;
        int count = 0;
        boolean nbt = false;
        if (o.has("result")) {
            JsonObject r = o.getAsJsonObject("result");
            result = r.get("item").getAsString();
            count = r.get("count").getAsInt();
            nbt = r.has("nbt");
        }
        return new RecipeRecord(o.get("id").getAsString(), o.get("type").getAsString(), o.get("serializer").getAsString(),
                o.get("special").getAsBoolean(), o.has("json") ? o.getAsJsonObject("json") : null, inputs, result, count, nbt);
    }

    private static List<String> strings(JsonArray array) {
        List<String> out = new ArrayList<>(array.size());
        for (JsonElement e : array) out.add(e.getAsString());
        return out;
    }
}
