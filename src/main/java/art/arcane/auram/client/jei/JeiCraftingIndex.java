package art.arcane.auram.client.jei;

import art.arcane.auram.mixin.jei.JeiRecipeMapAccessor;
import art.arcane.auram.mixin.jei.JeiRecipeTableAccessor;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.library.recipes.collect.IngredientToRecipesMap;
import mezz.jei.library.recipes.collect.RecipeMap;
import art.arcane.auram.join.JoinSnapshots;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import com.mojang.logging.LogUtils;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.library.ingredients.IIngredientSupplier;
import mezz.jei.library.plugins.vanilla.ingredients.ItemStackHelper;
import net.minecraft.Util;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.slf4j.Logger;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public final class JeiCraftingIndex {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String FILE = "jei-crafting-index.v2.gz";
    private static final int MAGIC = 0x4A435231;
    private static final int MAX_RECIPES = 150_000;
    private static final int MAX_MEMBERS = 4_000_000;
    private static final int MAX_ONE_SLOT = 4096;

    private static final Map<ResourceLocation, Projection> prepared = new HashMap<>();
    private static Registration registration;
    private static boolean dirty;
    private static CompletableFuture<Void> writer = CompletableFuture.completedFuture(null);

    private JeiCraftingIndex() {}

    static void invalidate() {
        registration = null;
        saveIfChanged();
        prepared.clear();
    }

    static void prepare() {
        if (registration != null) return;
        read().forEach((name, saved) -> {
            var id = ResourceLocation.tryParse(name);
            var projection = saved.bind();
            if (id != null && projection != null) prepared.put(id, projection);
        });
        for (var recipe : JoinSnapshots.portableClientRecipes()) {
            if (supports(recipe) && !prepared.containsKey(recipe.getId())) {
                remember((CraftingRecipe) recipe, RegistryAccess.EMPTY);
            }
        }
        // Each column is one JEI (role, ingredient UID, category) lookup. Encode the
        // category membership and row-to-column edges once, while the pack is loading.
        Map<Column, Integer> indices = new HashMap<>();
        Map<ResourceLocation, Row> rows = new HashMap<>();
        Map<RecipeIngredientRole, Map<Item, IntArrayList>> postings = new EnumMap<>(RecipeIngredientRole.class);
        postings.put(RecipeIngredientRole.INPUT, new IdentityHashMap<>());
        postings.put(RecipeIngredientRole.OUTPUT, new IdentityHashMap<>());
        prepared.forEach((id, projection) -> {
            int ordinal = rows.size();
            int[] columns = new int[projection.inputs.size() + 1];
            int i = 0;
            for (var item : projection.inputs) {
                columns[i++] = column(indices, RecipeIngredientRole.INPUT, item);
                postings.get(RecipeIngredientRole.INPUT).computeIfAbsent(item, ignored -> new IntArrayList()).add(ordinal);
            }
            columns[i] = column(indices, RecipeIngredientRole.OUTPUT, projection.result);
            postings.get(RecipeIngredientRole.OUTPUT).computeIfAbsent(projection.result, ignored -> new IntArrayList()).add(ordinal);
            rows.put(id, new Row(ordinal, projection, columns));
        });
        Column[] columns = new Column[indices.size()];
        indices.forEach((column, i) -> columns[i] = column);
        registration = new Registration(rows, columns, postings);
        LOGGER.info("Prepared {} JEI crafting registrations across {} lookup columns", rows.size(), columns.length);
        saveIfChanged();
    }

    private static int column(Map<Column, Integer> indices, RecipeIngredientRole role, Item item) {
        return indices.computeIfAbsent(new Column(role, item), ignored -> indices.size());
    }

    private record Column(RecipeIngredientRole role, Item item) {}
    private record Row(int ordinal, Projection projection, int[] columns) {}
    private record Registration(Map<ResourceLocation, Row> rows, Column[] columns,
                                Map<RecipeIngredientRole, Map<Item, IntArrayList>> postings) {}

    public static boolean supports(Object value) {
        return (value != null && value.getClass() == ShapedRecipe.class && ((ShapedRecipe) value).getSerializer() == RecipeSerializer.SHAPED_RECIPE)
                || (value != null && value.getClass() == ShapelessRecipe.class && ((ShapelessRecipe) value).getSerializer() == RecipeSerializer.SHAPELESS_RECIPE);
    }

    public static void remember(CraftingRecipe recipe, RegistryAccess registries) {
        var projection = Projection.capture(recipe, registries);
        if (projection == null || prepared.size() >= MAX_RECIPES) return;
        prepared.put(recipe.getId(), projection);
        dirty = true;
    }

    public static void saveIfChanged() {
        if (!dirty) return;
        dirty = false;
        // Entries are immutable and contain their registry names already. The worker only encodes strings.
        Map<ResourceLocation, Projection> entries = Map.copyOf(prepared);
        writer = writer.thenRunAsync(() -> write(entries), Util.ioPool());
    }

    private static Map<String, Saved> read() {
        try (var input = JeiTitleIndexFile.read(FILE)) {
            if (input.readInt() != MAGIC) return Map.of();
            int entries = input.readInt();
            if (entries < 0 || entries > MAX_RECIPES) return Map.of();
            int remaining = MAX_MEMBERS;
            Map<String, Saved> saved = new HashMap<>();
            for (int i = 0; i < entries; i++) {
                String id = input.readUTF();
                String output = input.readUTF();
                int slots = input.readUnsignedByte();
                if (slots == 0 || slots > 9) return Map.of();
                List<List<String>> names = new ArrayList<>(slots);
                for (int slot = 0; slot < slots; slot++) {
                    int count = input.readUnsignedShort();
                    remaining -= count;
                    if (count > MAX_ONE_SLOT || remaining < 0) return Map.of();
                    List<String> members = new ArrayList<>(count);
                    for (int item = 0; item < count; item++) members.add(input.readUTF());
                    names.add(members);
                }
                saved.put(id, new Saved(names, output));
            }
            return input.read() == -1 ? saved : Map.of();
        } catch (IOException | RuntimeException e) {
            LOGGER.debug("JEI persistent crafting index unavailable", e);
            return Map.of();
        }
    }

    private static void write(Map<ResourceLocation, Projection> entries) {
        try {
            JeiTitleIndexFile.write(FILE, output -> {
                output.writeInt(MAGIC);
                output.writeInt(entries.size());
                for (var entry : entries.entrySet()) {
                    Saved saved = entry.getValue().saved;
                    output.writeUTF(entry.getKey().toString());
                    output.writeUTF(saved.output);
                    output.writeByte(saved.slots.size());
                    for (var slot : saved.slots) {
                        output.writeShort(slot.size());
                        for (String member : slot) output.writeUTF(member);
                    }
                }
            });
            LOGGER.info("Stored {} static JEI crafting lookups", entries.size());
        } catch (IOException | RuntimeException e) {
            LOGGER.debug("Could not persist JEI crafting lookups", e);
        }
    }

    private record Saved(List<List<String>> slots, String output) {
        private Projection bind() {
            Item result = item(output);
            if (result == null) return null;
            List<List<Item>> inputs = new ArrayList<>(slots.size());
            for (var slot : slots) {
                List<Item> members = new ArrayList<>(slot.size());
                for (String name : slot) {
                    Item member = item(name);
                    if (member == null) return null;
                    members.add(member);
                }
                inputs.add(members);
            }
            return new Projection(this, inputs, result);
        }

        private static Item item(String name) {
            ResourceLocation id = ResourceLocation.tryParse(name);
            return id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        }
    }

    private static final class Projection {
        private final Saved saved;
        private final List<List<Item>> slots;
        private final List<Item> inputs;
        private final Item result;

        private Projection(Saved saved, List<List<Item>> slots, Item result) {
            this.saved = saved;
            this.slots = slots;
            var inputSet = new LinkedHashSet<Item>();
            slots.forEach(inputSet::addAll);
            this.inputs = List.copyOf(inputSet);
            this.result = result;
        }

        private static Projection capture(CraftingRecipe recipe, RegistryAccess registries) {
            ItemStack output = recipe.getResultItem(registries);
            if (!plain(output)) return null;
            var ingredients = recipe.getIngredients();
            if (ingredients.isEmpty() || ingredients.size() > 9) return null;
            List<List<Item>> slots = new ArrayList<>(ingredients.size());
            List<List<String>> names = new ArrayList<>(ingredients.size());
            for (var ingredient : ingredients) {
                if (ingredient.getClass() != Ingredient.class || !ingredient.isVanilla()) return null;
                ItemStack[] stacks = ingredient.getItems();
                if (stacks.length > MAX_ONE_SLOT) return null;
                List<Item> members = new ArrayList<>(stacks.length);
                List<String> ids = new ArrayList<>(stacks.length);
                for (ItemStack stack : stacks) {
                    if (!plain(stack)) return null;
                    Item item = stack.getItem();
                    members.add(item);
                    ids.add(BuiltInRegistries.ITEM.getKey(item).toString());
                }
                slots.add(members);
                names.add(ids);
            }
            return new Projection(new Saved(names, BuiltInRegistries.ITEM.getKey(output.getItem()).toString()),
                    slots, output.getItem());
        }

        private boolean matches(CraftingRecipe recipe, RegistryAccess registries) {
            var output = recipe.getResultItem(registries);
            if (!plain(output) || output.getItem() != result) return false;
            var ingredients = recipe.getIngredients();
            if (ingredients.size() != slots.size()) return false;
            for (int slot = 0; slot < slots.size(); slot++) {
                var ingredient = ingredients.get(slot);
                if (ingredient.getClass() != Ingredient.class || !ingredient.isVanilla()) return false;
                ItemStack[] live = ingredient.getItems();
                var expected = slots.get(slot);
                if (live.length != expected.size()) return false;
                for (int member = 0; member < live.length; member++) {
                    if (!plain(live[member]) || live[member].getItem() != expected.get(member)) return false;
                }
            }
            return true;
        }

        private static boolean plain(ItemStack stack) {
            return !stack.isEmpty() && !stack.hasTag();
        }
    }

    // The pack owns the inverted index (item -> recipe ordinals). Each JEI manager
    // binds ordinals to the real recipe objects and their registration order. Materialize
    // only requested lookup lists, including interleaved dynamic and repeated submissions.
    private static final class CraftingLookup extends IngredientToRecipesMap<CraftingRecipe> {
        private final Map<Item, IntArrayList> postings;
        private final int[] first;
        private final Map<Integer, IntArrayList> repeats = new HashMap<>();
        private final List<CraftingRecipe> ordered = new ArrayList<>();
        private final Map<Object, IntArrayList> dynamic = new HashMap<>();
        private final Map<Object, ArrayList<CraftingRecipe>> queried = new HashMap<>();

        CraftingLookup(Registration pack, RecipeIngredientRole role) {
            postings = pack.postings.get(role);
            first = new int[pack.rows.size()];
        }

        void bind(int row, CraftingRecipe recipe, Collection<Item> items) {
            int position = ordered.size();
            ordered.add(recipe);
            if (first[row] == 0) first[row] = position + 1;
            else repeats.computeIfAbsent(row, ignored -> new IntArrayList()).add(position);
            if (!queried.isEmpty()) {
                for (Item item : items) {
                    var existing = queried.get(item);
                    if (existing != null) existing.add(recipe);
                }
            }
        }

        @Override
        public void add(CraftingRecipe recipe, Collection<Object> uids) {
            int position = ordered.size();
            ordered.add(recipe);
            for (Object uid : uids) {
                dynamic.computeIfAbsent(uid, ignored -> new IntArrayList()).add(position);
                var existing = queried.get(uid);
                if (existing != null) existing.add(recipe);
            }
        }

        @Override
        public List<CraftingRecipe> get(Object uid) {
            var list = queried.get(uid);
            if (list != null) return Collections.unmodifiableList(list);
            var positions = new IntArrayList();
            var rows = postings.get(uid);
            if (rows != null) {
                for (int i = 0; i < rows.size(); i++) {
                    int row = rows.getInt(i);
                    if (first[row] == 0) continue;
                    positions.add(first[row] - 1);
                    var other = repeats.get(row);
                    if (other != null) positions.addAll(other);
                }
            }
            var extra = dynamic.get(uid);
            if (extra != null) positions.addAll(extra);
            if (positions.isEmpty()) return List.of();
            positions.sort((it.unimi.dsi.fastutil.ints.IntComparator) null);
            list = new ArrayList<>(positions.size());
            for (int i = 0; i < positions.size(); i++) list.add(ordered.get(positions.getInt(i)));
            queried.put(uid, list);
            return Collections.unmodifiableList(list);
        }

        @Override
        public void compact() {
            queried.values().forEach(ArrayList::trimToSize);
            dynamic.values().forEach(IntArrayList::trim);
        }
    }

    public static final class RecipeBindings {
        private final IIngredientManager manager;
        private final ItemStackHelper helper;
        private final Map<Item, Optional<ITypedIngredient<ItemStack>>> bound = new IdentityHashMap<>();
        private final Registration generation = registration;
        private final BitSet liveColumns = new BitSet();
        private final Map<RecipeIngredientRole, CraftingLookup> lookups = new EnumMap<>(RecipeIngredientRole.class);
        private int hits;

        public RecipeBindings(IIngredientManager manager) {
            this.manager = manager;
            var candidate = manager.getIngredientHelper(VanillaTypes.ITEM_STACK);
            helper = candidate.getClass() == ItemStackHelper.class ? (ItemStackHelper) candidate : null;
        }

        public void attach(Map<RecipeIngredientRole, RecipeMap> maps) {
            if (generation == null || helper == null) return;
            for (var role : generation.postings.keySet()) {
                var map = (JeiRecipeMapAccessor) maps.get(role);
                var table = (JeiRecipeTableAccessor) map.auram$table();
                var lookup = new CraftingLookup(generation, role);
                table.auram$types().put(RecipeTypes.CRAFTING, lookup);
                lookups.put(role, lookup);
            }
        }

        public boolean bind(CraftingRecipe recipe, RegistryAccess registries, Map<RecipeIngredientRole, RecipeMap> maps) {
            if (lookups.isEmpty() || generation != registration) return false;
            var row = generation.rows.get(recipe.getId());
            if (row == null || !row.projection.matches(recipe, registries)) return false;
            // Validate the entire row before publishing an entry. A custom subtype or a
            // missing server item must go through JEI's ordinary ingredient/layout path.
            for (int index : row.columns) {
                if (!liveColumns.get(index) && typed(generation.columns[index].item).isEmpty()) return false;
            }
            for (int index : row.columns) {
                if (!liveColumns.get(index)) {
                    var column = generation.columns[index];
                    ((JeiRecipeMapAccessor) maps.get(column.role)).auram$categories().put(column.item, RecipeTypes.CRAFTING);
                    liveColumns.set(index);
                }
            }
            lookups.get(RecipeIngredientRole.INPUT).bind(row.ordinal, recipe, row.projection.inputs);
            lookups.get(RecipeIngredientRole.OUTPUT).bind(row.ordinal, recipe, List.of(row.projection.result));
            hits++;
            return true;
        }

        public IIngredientSupplier lookup(CraftingRecipe recipe, RegistryAccess registries) {
            Projection projection = prepared.get(recipe.getId());
            if (helper == null || projection == null || !projection.matches(recipe, registries)) return null;
            var result = typed(projection.result);
            if (result.isEmpty()) return null;
            List<ITypedIngredient<?>> inputs = new ArrayList<>(projection.inputs.size());
            for (Item member : projection.inputs) {
                var ingredient = typed(member);
                if (ingredient.isEmpty()) return null;
                inputs.add(ingredient.get());
            }
            hits++;
            return role -> switch (role) {
                case INPUT -> inputs;
                case OUTPUT -> List.of(result.get());
                default -> List.of();
            };
        }

        public void finish() {
            LOGGER.info("JEI reused {} validated static crafting lookups", hits);
            bound.clear();
            liveColumns.clear();
            saveIfChanged();
        }

        private Optional<ITypedIngredient<ItemStack>> typed(Item item) {
            return bound.computeIfAbsent(item, type -> {
                var stack = new ItemStack(type);
                if (helper.hasSubtypes(stack) || !helper.isIngredientOnServer(stack)) return Optional.empty();
                return manager.createTypedIngredient(VanillaTypes.ITEM_STACK, stack);
            });
        }
    }
}
