package art.arcane.auram.emc.capture;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** Final recipe JSON from datapacks and the KubeJS overrides for the current reload. */
public final class RecipeJsonStore {
    private static Map<ResourceLocation, RecipeJsonPages.Entry> datapack = Map.of();
    private static final Map<ResourceLocation, RecipeJsonPages.Entry> scripted = new HashMap<>();
    private static RecipeJsonPages scriptPages = new RecipeJsonPages();
    private static Snapshot snapshot;

    private RecipeJsonStore() {}

    public static synchronized void recordDatapack(Map<ResourceLocation, JsonElement> recipes) {
        var pages = new RecipeJsonPages();
        var next = new HashMap<ResourceLocation, RecipeJsonPages.Entry>();
        recipes.forEach((id, json) -> {
            if (json != null && json.isJsonObject()) next.put(id, pages.append(json.getAsJsonObject()));
        });
        datapack = next;
        scripted.clear();
        scriptPages = new RecipeJsonPages();
        snapshot = null;
    }

    public static synchronized void recordScripted(ResourceLocation id, JsonObject json) {
        if (id != null && json != null) {
            scripted.put(id, scriptPages.append(json));
            snapshot = null;
        }
    }

    /** A dump holds these indexes through its last row, including across a concurrent reload. */
    public static synchronized Snapshot snapshot() {
        if (snapshot == null) snapshot = new Snapshot(datapack, Map.copyOf(scripted));
        return snapshot;
    }

    public static final class Snapshot {
        private final Map<ResourceLocation, RecipeJsonPages.Entry> datapack;
        private final Map<ResourceLocation, RecipeJsonPages.Entry> scripted;

        private Snapshot(Map<ResourceLocation, RecipeJsonPages.Entry> datapack,
                         Map<ResourceLocation, RecipeJsonPages.Entry> scripted) {
            this.datapack = datapack;
            this.scripted = scripted;
        }

        public JsonObject get(ResourceLocation id) {
            var entry = scripted.get(id);
            if (entry == null) entry = datapack.get(id);
            return entry == null ? null : entry.read();
        }

        public boolean scripted(ResourceLocation id) { return scripted.containsKey(id); }
        public int datapackSize() { return datapack.size(); }
        public int scriptedSize() { return scripted.size(); }
    }

    public static JsonObject get(ResourceLocation id) { return snapshot().get(id); }
    public static synchronized boolean scripted(ResourceLocation id) { return scripted.containsKey(id); }
    public static synchronized int datapackSize() { return datapack.size(); }
    public static synchronized int scriptedSize() { return scripted.size(); }
}
