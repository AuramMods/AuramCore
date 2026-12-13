package art.arcane.auram.join;

import io.netty.buffer.Unpooled;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Only the vanilla shaped and shapeless codecs with vanilla ingredients are portable here.
 * In particular, a mod recipe which generates its payload during OnDatapackSync stays live.
 */
final class SharedRecipeSnapshot {
    static final int BUCKET_COUNT = 256;
    private static final Comparator<Recipe<?>> BY_ID = Comparator.comparing(Recipe::getId);

    private SharedRecipeSnapshot() {}

    static ServerRecipes capture(Collection<Recipe<?>> all) {
        List<List<Recipe<?>>> buckets = new ArrayList<>(BUCKET_COUNT);
        for (int i = 0; i < BUCKET_COUNT; i++) buckets.add(new ArrayList<>());
        for (Recipe<?> recipe : all) {
            if (isPortable(recipe)) {
                buckets.get(recipe.getId().hashCode() & (BUCKET_COUNT - 1)).add(recipe);
            }
        }

        var indices = new HashMap<ResourceLocation, Reference>();
        for (int bucket = 0; bucket < BUCKET_COUNT; bucket++) {
            List<Recipe<?>> recipes = buckets.get(bucket);
            recipes.sort(BY_ID);
            for (int index = 0; index < recipes.size(); index++) {
                var recipe = recipes.get(index);
                indices.put(recipe.getId(), new Reference(recipe, ((index + 1) * BUCKET_COUNT) + bucket));
            }
        }
        return new ServerRecipes(List.copyOf(buckets), Map.copyOf(indices));
    }

    static byte[] write(List<Recipe<?>> recipes) {
        var palette = new LinkedHashMap<ResourceLocation, Integer>();
        var content = new PortableRecipeBuffer(Unpooled.buffer(), palette, null);
        var section = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new ClientboundUpdateRecipesPacket(recipes).write(content);
            section.writeCollection(palette.keySet(), FriendlyByteBuf::writeResourceLocation);
            section.writeBytes(content);
            byte[] bytes = new byte[section.readableBytes()];
            section.readBytes(bytes);
            return bytes;
        } finally {
            section.release();
            content.release();
        }
    }

    static List<Recipe<?>> read(byte[] bytes) {
        var buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes));
        try {
            var names = buffer.readList(FriendlyByteBuf::readResourceLocation);
            List<Item> items = new ArrayList<>(names.size());
            for (ResourceLocation name : names) {
                var item = BuiltInRegistries.ITEM.getOptional(name);
                if (item.isEmpty()) return null;
                items.add(item.get());
            }
            var content = new PortableRecipeBuffer(buffer, null, items);
            List<Recipe<?>> recipes = new ClientboundUpdateRecipesPacket(content).getRecipes();
            if (content.isReadable() || recipes.stream().anyMatch(recipe -> !isPortable(recipe))) {
                throw new IllegalArgumentException("Invalid shared recipe data");
            }
            return List.copyOf(recipes);
        } finally {
            buffer.release();
        }
    }

    static boolean isPortable(Recipe<?> recipe) {
        Class<?> type = recipe.getClass();
        return ((type == ShapedRecipe.class && recipe.getSerializer() == RecipeSerializer.SHAPED_RECIPE)
                || (type == ShapelessRecipe.class && recipe.getSerializer() == RecipeSerializer.SHAPELESS_RECIPE))
                && recipe.getIngredients().stream().allMatch(Ingredient::isVanilla);
    }

    // A vanilla recipe exposes mutable stacks and its ingredient list. Publish fresh copies to each
    // client RecipeManager so a plugin cannot mutate the prepared data used for the next world.
    static Recipe<?> copy(Recipe<?> recipe) {
        NonNullList<Ingredient> ingredients = NonNullList.withSize(recipe.getIngredients().size(), Ingredient.EMPTY);
        for (int i = 0; i < ingredients.size(); i++) {
            ingredients.set(i, Ingredient.of(Arrays.stream(recipe.getIngredients().get(i).getItems()).map(ItemStack::copy)));
        }
        ItemStack result = recipe.getResultItem(RegistryAccess.EMPTY).copy();
        if (recipe instanceof ShapedRecipe shaped) {
            return new ShapedRecipe(shaped.getId(), shaped.getGroup(), shaped.category(), shaped.getWidth(),
                    shaped.getHeight(), ingredients, result, shaped.showNotification());
        }
        ShapelessRecipe shapeless = (ShapelessRecipe) recipe;
        return new ShapelessRecipe(shapeless.getId(), shapeless.getGroup(), shapeless.category(), result, ingredients);
    }

    record ServerRecipes(List<List<Recipe<?>>> buckets, Map<ResourceLocation, Reference> indices) {
        Partition partition(List<Recipe<?>> current, BitSet matchingBuckets,
                            JoinRecipeGeneration generation, BitSet unavailable) {
            int[] layout = new int[current.size()];
            List<Recipe<?>> live = new ArrayList<>();
            boolean omitted = false;
            for (int i = 0; i < current.size(); i++) {
                Recipe<?> recipe = current.get(i);
                Reference reference = indices.get(recipe.getId());
                if (reference != null && reference.recipe() == recipe
                        && matchingBuckets.get(reference.code() % BUCKET_COUNT)) {
                    layout[i] = reference.code();
                    omitted = true;
                } else {
                    int extra = generation == null ? 0 : generation.reference(recipe);
                    if (extra < 0 && !unavailable.get(-1 - extra)) {
                        layout[i] = extra;
                        omitted = true;
                    } else {
                        live.add(recipe);
                    }
                }
            }
            return omitted ? new Partition(layout, live) : null;
        }
    }

    private record Reference(Recipe<?> recipe, int code) {}

    record Partition(int[] layout, List<Recipe<?>> live) {
        static List<Recipe<?>> restore(int[] layout, SharedJoinSnapshot.ClientSnapshot snapshot, List<Recipe<?>> live,
                                       JoinRecipeGeneration generation) {
            var result = new BoundJoinRecipes(layout.length, snapshot, generation);
            int nextLive = 0;
            for (int code : layout) {
                Recipe<?> recipe;
                if (code == 0) recipe = live.get(nextLive++);
                else if (code < 0 && generation != null) recipe = generation.bind(code);
                else if (code > 0 && snapshot != null) recipe = copy(snapshot.buckets().get(code % BUCKET_COUNT).get(code / BUCKET_COUNT - 1));
                else throw new IllegalArgumentException("Missing recipe generation");
                result.bind(code, recipe);
            }
            if (nextLive != live.size()) throw new IllegalArgumentException("Recipe snapshot does not match the live recipe list");
            return result;
        }
    }
}
