package art.arcane.auram.emc.capture;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Final recipe JSON for every recipe id seen during the last recipe reload.
 * Datapack JSON is recorded first; KubeJS replaces it with the JSON it actually
 * built each recipe from, so script edits are reflected.
 */
public final class RecipeJsonStore {
    private static final Map<ResourceLocation, JsonObject> DATAPACK = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, JsonObject> SCRIPTED = new ConcurrentHashMap<>();

    private RecipeJsonStore() {
    }

    public static void recordDatapack(Map<ResourceLocation, JsonElement> recipes) {
        DATAPACK.clear();
        SCRIPTED.clear();
        recipes.forEach((id, json) -> {
            if (json != null && json.isJsonObject()) DATAPACK.put(id, json.getAsJsonObject().deepCopy());
        });
    }

    public static void recordScripted(ResourceLocation id, JsonObject json) {
        if (id != null && json != null) SCRIPTED.put(id, json.deepCopy());
    }

    public static JsonObject get(ResourceLocation id) {
        JsonObject scripted = SCRIPTED.get(id);
        return scripted != null ? scripted : DATAPACK.get(id);
    }

    public static boolean scripted(ResourceLocation id) {
        return SCRIPTED.containsKey(id);
    }

    public static int datapackSize() {
        return DATAPACK.size();
    }

    public static int scriptedSize() {
        return SCRIPTED.size();
    }
}
