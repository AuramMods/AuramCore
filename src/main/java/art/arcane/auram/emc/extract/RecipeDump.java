package art.arcane.auram.emc.extract;

import art.arcane.auram.emc.capture.RecipeJsonStore;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.common.ForgeHooks;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

/** Raw, lossless-as-possible export of the live recipe and item state for offline analysis. */
public final class RecipeDump {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private RecipeDump() {
    }

    public static Path write(MinecraftServer server) throws IOException {
        Path dir = server.getServerDirectory().toPath().resolve("auram/emc/dump");
        Files.createDirectories(dir);
        var access = server.registryAccess();
        var captured = RecipeJsonStore.snapshot();
        Map<String, int[]> perType = new TreeMap<>();
        try (BufferedWriter out = Files.newBufferedWriter(dir.resolve("recipes.jsonl"), StandardCharsets.UTF_8)) {
            for (Recipe<?> recipe : server.getRecipeManager().getRecipes()) {
                JsonObject row = recipeRow(recipe, access, captured);
                int[] counts = perType.computeIfAbsent(row.get("type").getAsString(), k -> new int[3]);
                counts[0]++;
                if (row.get("generic").getAsBoolean()) counts[1]++;
                if (row.has("json")) counts[2]++;
                out.write(GSON.toJson(row));
                out.newLine();
            }
        }
        try (BufferedWriter out = Files.newBufferedWriter(dir.resolve("items.jsonl"), StandardCharsets.UTF_8)) {
            for (Item item : BuiltInRegistries.ITEM) {
                out.write(GSON.toJson(itemRow(item)));
                out.newLine();
            }
        }
        Files.writeString(dir.resolve("item-tags.json"), GSON.toJson(itemTags(access)), StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("registries.json"), GSON.toJson(registries(access)), StandardCharsets.UTF_8);
        JsonObject summary = new JsonObject();
        summary.addProperty("datapackJson", captured.datapackSize());
        summary.addProperty("scriptedJson", captured.scriptedSize());
        JsonObject types = new JsonObject();
        perType.forEach((type, c) -> {
            JsonObject t = new JsonObject();
            t.addProperty("recipes", c[0]);
            t.addProperty("generic", c[1]);
            t.addProperty("json", c[2]);
            types.add(type, t);
        });
        summary.add("types", types);
        Files.writeString(dir.resolve("summary.json"), new GsonBuilder().setPrettyPrinting().create().toJson(summary), StandardCharsets.UTF_8);
        return dir;
    }

    /** One recipe as the economy reader sees it: captured JSON plus the generic API view. */
    public static JsonObject recipeRow(Recipe<?> recipe, RegistryAccess access) {
        return recipeRow(recipe, access, RecipeJsonStore.snapshot());
    }

    public static JsonObject recipeRow(Recipe<?> recipe, RegistryAccess access, RecipeJsonStore.Snapshot captured) {
        JsonObject row = new JsonObject();
        ResourceLocation id = recipe.getId();
        ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        ResourceLocation serializer = BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer());
        row.addProperty("id", id.toString());
        row.addProperty("type", String.valueOf(type));
        row.addProperty("serializer", String.valueOf(serializer));
        row.addProperty("class", recipe.getClass().getName());
        row.addProperty("special", recipe.isSpecial());
        JsonArray ingredients = new JsonArray();
        boolean generic = false;
        try {
            for (Ingredient ingredient : recipe.getIngredients()) ingredients.add(ingredientJson(ingredient));
            ItemStack result = recipe.getResultItem(access);
            if (result != null && !result.isEmpty()) {
                row.add("result", stackJson(result));
                generic = !recipe.getIngredients().isEmpty();
            }
        } catch (RuntimeException | LinkageError e) {
            row.addProperty("genericError", e.toString());
        }
        row.add("ingredients", ingredients);
        row.addProperty("generic", generic);
        JsonObject json = captured.get(id);
        if (json != null) {
            row.add("json", json);
            row.addProperty("scripted", captured.scripted(id));
        }
        return row;
    }

    public static JsonObject itemRow(Item item) {
        JsonObject row = new JsonObject();
        row.addProperty("id", BuiltInRegistries.ITEM.getKey(item).toString());
        ItemStack stack = new ItemStack(item);
        int burn = 0;
        try {
            burn = ForgeHooks.getBurnTime(stack, null);
        } catch (RuntimeException ignored) {
        }
        if (burn > 0) row.addProperty("burn", burn);
        row.addProperty("stack", stack.getMaxStackSize());
        if (stack.isDamageableItem()) row.addProperty("durability", stack.getMaxDamage());
        try {
            if (item.hasCraftingRemainingItem(stack)) {
                ItemStack remainder = item.getCraftingRemainingItem(stack);
                if (!remainder.isEmpty()) row.addProperty("remainder", BuiltInRegistries.ITEM.getKey(remainder.getItem()).toString());
            }
        } catch (RuntimeException ignored) {
        }
        if (item instanceof net.minecraft.world.item.BucketItem bucket) {
            var fluid = bucket.getFluid();
            if (fluid != net.minecraft.world.level.material.Fluids.EMPTY) row.addProperty("bucketFluid", BuiltInRegistries.FLUID.getKey(fluid).toString());
        }
        if (item instanceof net.minecraft.world.item.BlockItem block) row.addProperty("block", BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString());
        return row;
    }

    public static JsonObject itemTags(RegistryAccess access) {
        JsonObject tags = new JsonObject();
        access.registryOrThrow(Registries.ITEM).getTags().forEach(pair -> {
            JsonArray members = new JsonArray();
            pair.getSecond().forEach(holder -> members.add(holder.unwrapKey().map(k -> k.location().toString()).orElse("?")));
            tags.add(pair.getFirst().location().toString(), members);
        });
        return tags;
    }

    /** Entries and tags of every non-item registry that recipes can reference (fluids, Mekanism chemicals, ...). */
    public static JsonObject registries(RegistryAccess access) {
        JsonObject all = new JsonObject();
        access.registries().forEach(entry -> {
            String name = entry.key().location().toString();
            if (name.equals("minecraft:item") || name.startsWith("minecraft:worldgen")) return;
            if (!(name.contains("fluid") || name.startsWith("mekanism:") || name.contains("chemical") || name.contains("enchantment")
                    || name.contains("entity_type") || name.contains("block"))) return;
            JsonObject reg = new JsonObject();
            JsonArray ids = new JsonArray();
            entry.value().keySet().forEach(id -> ids.add(id.toString()));
            reg.add("entries", ids);
            JsonObject regTags = new JsonObject();
            entry.value().getTags().forEach(pair -> {
                JsonArray members = new JsonArray();
                pair.getSecond().forEach(holder -> members.add(holder.unwrapKey().map(k -> k.location().toString()).orElse("?")));
                regTags.add(pair.getFirst().location().toString(), members);
            });
            reg.add("tags", regTags);
            all.add(name, reg);
        });
        return all;
    }

    static JsonObject ingredientJson(Ingredient ingredient) {
        JsonObject row = new JsonObject();
        try {
            row.add("spec", ingredient.toJson());
        } catch (RuntimeException e) {
            row.addProperty("specError", e.getClass().getSimpleName());
        }
        JsonArray items = new JsonArray();
        ItemStack[] stacks = ingredient.getItems();
        for (ItemStack stack : stacks) items.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString() + (stack.getCount() != 1 ? "*" + stack.getCount() : ""));
        row.add("items", items);
        return row;
    }

    static JsonObject stackJson(ItemStack stack) {
        JsonObject row = new JsonObject();
        row.addProperty("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        row.addProperty("count", stack.getCount());
        if (stack.hasTag()) row.addProperty("nbt", stack.getTag().toString());
        return row;
    }
}
