package art.arcane.auram.emc.core;

import com.google.gson.JsonObject;

import java.util.List;

/**
 * Everything the reader needs about one live recipe. Built from the running server or from a dump.
 *
 * @param json             final recipe JSON (datapack or KubeJS), or null when the recipe was built in code
 * @param genericInputs    {@code Recipe.getIngredients()}, each ingredient as its matching item ids
 * @param genericResult    {@code Recipe.getResultItem()} item id, or null
 */
public record RecipeRecord(String id, String recipeType, String serializer, boolean special, JsonObject json,
                           List<List<String>> genericInputs, String genericResult, int genericCount,
                           boolean genericResultNbt) {
}
