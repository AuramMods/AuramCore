package art.arcane.auram.emc.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Per-serializer overrides for {@link RecipeReader}: key roles, types to skip, and default energy for
 * machines whose recipes don't state it. Loaded from {@code /auram/emc/recipe_schemas.json}.
 */
public final class RecipeSchemas {
    /** Recipe keys that name a non-FE energy cost, mapped to their energy node. */
    public static final Map<String, String> ENERGY_KEYS = new LinkedHashMap<>();

    static {
        ENERGY_KEYS.put("mana", EconomyGraph.MANA);
        ENERGY_KEYS.put("sourceCost", EconomyGraph.SOURCE);
        ENERGY_KEYS.put("source", EconomyGraph.SOURCE);
        ENERGY_KEYS.put("syphon", EconomyGraph.LP);
        ENERGY_KEYS.put("altarSyphon", EconomyGraph.LP);
    }

    public record Schema(boolean skip, Map<String, RecipeReader.Role> roles, double defaultFe) {
        RecipeReader.Role role(String key) {
            return roles.get(key);
        }
    }

    private static final Schema DEFAULT = new Schema(false, Map.of(), 0);
    private final Map<String, Schema> schemas = new HashMap<>();
    private final Set<String> harmlessNbtKeys = new HashSet<>();

    public static RecipeSchemas load() {
        RecipeSchemas schemas = new RecipeSchemas();
        try (InputStream in = RecipeSchemas.class.getResourceAsStream("/auram/emc/recipe_schemas.json")) {
            if (in != null) schemas.read(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read EMC recipe schemas", e);
        }
        return schemas;
    }

    void read(JsonObject root) {
        if (root.has("harmlessNbtKeys")) root.getAsJsonArray("harmlessNbtKeys").forEach(e -> harmlessNbtKeys.add(e.getAsString()));
        JsonObject types = root.getAsJsonObject("types");
        for (Map.Entry<String, JsonElement> entry : types.entrySet()) {
            JsonObject t = entry.getValue().getAsJsonObject();
            Map<String, RecipeReader.Role> roles = new HashMap<>();
            if (t.has("roles")) {
                for (Map.Entry<String, JsonElement> r : t.getAsJsonObject("roles").entrySet()) {
                    roles.put(r.getKey(), RecipeReader.Role.valueOf(r.getValue().getAsString().toUpperCase()));
                }
            }
            Schema schema = new Schema(t.has("skip") && t.get("skip").getAsBoolean(), roles,
                    t.has("fe") ? t.get("fe").getAsDouble() : 0);
            for (String name : entry.getKey().split(",")) schemas.put(name.trim(), schema);
        }
    }

    public Schema get(String type) {
        Schema exact = schemas.get(type);
        if (exact != null) return exact;
        int colon = type.indexOf(':');
        if (colon > 0) {
            Schema mod = schemas.get(type.substring(0, colon) + ":*");
            if (mod != null) return mod;
        }
        return DEFAULT;
    }

    /**
     * NBT keys an NBT processor turns into extra EMC (enchantments, stored EMC, contained items, trims, sherds,
     * potions). ProjectE prices any other NBT at the plain item's value, so a recipe with such an output is a
     * valid producer of the plain item.
     */
    private static final java.util.List<String> VALUED_NBT = java.util.List.of("Enchantments", "StoredEnchantments", "StoredEMC",
            "Items", "Inventory", "mekData", "Trim", "sherds", "Potion", "CustomPotionEffects", "StoredXP", "affix_data");

    /** True when an output's NBT carries nothing a processor values, so the item id alone prices it. */
    public boolean harmlessNbt(JsonElement nbt) {
        if (nbt == null || nbt.isJsonNull()) return true;
        String text = nbt.isJsonPrimitive() ? nbt.getAsString() : nbt.toString();
        for (String key : VALUED_NBT) if (text.contains(key)) return false;
        return true;
    }
}
