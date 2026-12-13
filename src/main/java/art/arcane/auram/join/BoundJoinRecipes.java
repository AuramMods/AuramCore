package art.arcane.auram.join;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.AbstractList;
import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.RandomAccess;
import java.util.Set;

/** Bind the two prepared ID indexes to fresh connection-owned recipes; only deltas need a new ID map. */
public final class BoundJoinRecipes extends AbstractList<Recipe<?>> implements RandomAccess {
    private final Recipe<?>[] ordered;
    private final Map<ResourceLocation, Integer> baseIndex;
    private final Recipe<?>[][] baseRows;
    private final JoinRecipeGeneration generation;
    private final Recipe<?>[] extraRows;
    private final Map<ResourceLocation, Recipe<?>> delta = new HashMap<>();
    private int count;

    BoundJoinRecipes(int size, SharedJoinSnapshot.ClientSnapshot snapshot, JoinRecipeGeneration generation) {
        ordered = new Recipe<?>[size];
        this.generation = generation;
        extraRows = new Recipe<?>[generation == null ? 0 : generation.size()];
        baseIndex = snapshot == null ? Map.of() : snapshot.recipeCodes();
        baseRows = new Recipe<?>[snapshot == null ? 0 : snapshot.buckets().size()][];
        for (int b = 0; b < baseRows.length; b++) baseRows[b] = new Recipe<?>[snapshot.buckets().get(b).size()];
    }

    void bind(int code, Recipe<?> recipe) {
        if (find(recipe.getId()) != null) throw new IllegalStateException("Duplicate recipe ignored with ID " + recipe.getId());
        ordered[count++] = recipe;
        if (code == 0) delta.put(recipe.getId(), recipe);
        else if (code < 0) extraRows[-1 - code] = recipe;
        else baseRows[code % SharedRecipeSnapshot.BUCKET_COUNT][code / SharedRecipeSnapshot.BUCKET_COUNT - 1] = recipe;
    }

    private Recipe<?> find(Object id) {
        if (id == null) return null;
        Integer base = baseIndex.get(id);
        if (base != null) {
            var recipe = baseRows[base % SharedRecipeSnapshot.BUCKET_COUNT][base / SharedRecipeSnapshot.BUCKET_COUNT - 1];
            if (recipe != null) return recipe;
        }
        Integer extra = generation == null ? null : generation.ordinal(id);
        if (extra != null && extraRows[extra] != null) return extraRows[extra];
        return delta.get(id);
    }

    @Override public int size() { return count; }
    @Override public Recipe<?> get(int i) { return ordered[java.util.Objects.checkIndex(i, count)]; }

    public Map<ResourceLocation, Recipe<?>> attach(Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> types) {
        // Preserve vanilla's mutable per-type HashMaps and their insertion/iteration order.
        for (int i = 0; i < count; i++) {
            var recipe = ordered[i];
            types.computeIfAbsent(recipe.getType(), ignored -> new HashMap<>()).put(recipe.getId(), recipe);
        }
        return Collections.unmodifiableMap(new AbstractMap<>() {
            @Override public Recipe<?> get(Object id) { return find(id); }
            @Override public boolean containsKey(Object id) { return find(id) != null; }
            @Override public int size() { return count; }
            @Override public Set<Entry<ResourceLocation, Recipe<?>>> entrySet() {
                return new AbstractSet<>() {
                    @Override public int size() { return count; }
                    @Override public Iterator<Entry<ResourceLocation, Recipe<?>>> iterator() {
                        var recipes = BoundJoinRecipes.this.iterator();
                        return new Iterator<>() {
                            @Override public boolean hasNext() { return recipes.hasNext(); }
                            @Override public Entry<ResourceLocation, Recipe<?>> next() {
                                var recipe = recipes.next();
                                return Map.entry(recipe.getId(), recipe);
                            }
                        };
                    }
                };
            }
        });
    }
}
