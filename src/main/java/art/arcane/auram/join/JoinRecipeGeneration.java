package art.arcane.auram.join;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.fml.ModList;

import java.io.IOException;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Name-based registration data. Each bind creates a fresh recipe, ingredient and result stack. */
final class JoinRecipeGeneration {
    private static final int MAGIC = 0x41524731; // ARG1
    private static final int MAX_VARIANTS = 65535;
    private static JoinRecipeGeneration bundled;
    private final List<Row> rows;
    private final Map<ResourceLocation, Integer> byId;
    final byte[] bytes;
    final byte[] digest;

    private JoinRecipeGeneration(List<Row> rows, byte[] bytes) {
        this.rows = List.copyOf(rows);
        this.bytes = bytes;
        this.digest = SharedJoinSnapshot.digest(bytes);
        var index = new HashMap<ResourceLocation, Integer>();
        for (int i = 0; i < rows.size(); i++) {
            if (index.put(rows.get(i).id, i) != null) throw new IllegalArgumentException("Duplicate recipe in generation");
        }
        this.byId = Map.copyOf(index);
    }

    static synchronized JoinRecipeGeneration bundled() {
        if (bundled != null) return bundled;
        try (var raw = JoinRecipeGeneration.class.getResourceAsStream("/auram/join-recipes.v1.gz");
             var input = new GZIPInputStream(Objects.requireNonNull(raw))) {
            bundled = read(input.readNBytes(SharedJoinSnapshot.MAX_BYTES + 1));
            return bundled;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read pack join recipe catalog", e);
        }
    }

    // The packaged catalog is a set of candidates. Verify every shipped row against the
    // effective server recipe; disabled recipes, overrides and generated inputs remain live.
    int reference(Recipe<?> recipe) {
        Integer i = byId.get(recipe.getId());
        return i != null && rows.get(i).matches(recipe) ? -(i + 1) : 0;
    }

    Integer ordinal(Object id) { return byId.get(id); }
    int size() { return rows.size(); }

    Recipe<?> bind(int code) {
        return rows.get(-1 - code).bind();
    }

    BitSet unavailable() {
        BitSet missing = new BitSet();
        for (int i = 0; i < rows.size(); i++) if (!rows.get(i).available()) missing.set(i);
        return missing;
    }

    static JoinRecipeGeneration capture(Collection<Recipe<?>> recipes) {
        var rows = new ArrayList<Row>();
        for (var recipe : recipes) {
            Row row = Row.tryCapture(recipe);
            if (row != null) rows.add(row);
        }
        rows.sort(Comparator.comparing(Row::id));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeInt(MAGIC);
            buffer.writeCollection(rows, (out, row) -> row.write(out));
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            return new JoinRecipeGeneration(rows, bytes);
        } finally {
            buffer.release();
        }
    }

    static JoinRecipeGeneration read(byte[] bytes) {
        if (bytes.length > SharedJoinSnapshot.MAX_BYTES) throw new IllegalArgumentException("Oversized join recipe catalog");
        var buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes));
        try {
            if (buf.readInt() != MAGIC) throw new IllegalArgumentException("Unknown recipe catalog format");
            int n = buf.readVarInt();
            if (n < 0 || n > SharedJoinSnapshot.MAX_RECIPES) throw new IllegalArgumentException("Invalid recipe count");
            var rows = new ArrayList<Row>(n);
            for (int i = 0; i < n; i++) rows.add(Row.read(buf));
            if (buf.isReadable()) throw new IllegalArgumentException("Trailing recipe data");
            return new JoinRecipeGeneration(rows, bytes);
        } finally {
            buf.release();
        }
    }

    // These exact codecs expose one vanilla ingredient and an ordinary output. Custom
    // ingredient codecs, NBT/capability-bearing stacks and mod serializer hooks stay live.
    private enum Kind {
        CUT(StonecutterRecipe.class, RecipeSerializer.STONECUTTER),
        SMELT(SmeltingRecipe.class, RecipeSerializer.SMELTING_RECIPE),
        BLAST(BlastingRecipe.class, RecipeSerializer.BLASTING_RECIPE),
        SMOKE(SmokingRecipe.class, RecipeSerializer.SMOKING_RECIPE),
        CAMPFIRE(CampfireCookingRecipe.class, RecipeSerializer.CAMPFIRE_COOKING_RECIPE),
        WOODCUT("hexerei", "woodcutting", "net.joefoxe.hexerei.data.recipes.WoodcutterRecipe"),
        SAW("mekanism", "sawing", "mekanism.common.recipe.impl.SawmillIRecipe");

        final Class<?> recipeClass;
        final RecipeSerializer<?> serializer;
        final ResourceLocation optionalSerializer;
        final String implementation;
        Kind(String mod, String path, String implementation) {
            recipeClass = null;
            serializer = null;
            optionalSerializer = ResourceLocation.fromNamespaceAndPath(mod, path);
            this.implementation = implementation;
        }
        Kind(Class<?> recipeClass, RecipeSerializer<?> serializer) {
            optionalSerializer = null;
            implementation = null;
            this.recipeClass = recipeClass;
            this.serializer = serializer;
        }
        boolean accepts(Recipe<?> recipe) {
            if (optionalSerializer != null) return recipe.getClass().getName().equals(implementation)
                    && optionalSerializer.equals(BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer()));
            return recipe.getClass() == recipeClass && recipe.getSerializer() == serializer;
        }
    }

    private record Stack(ResourceLocation item, int count) {
        static Stack capture(ItemStack stack) {
            if (stack.isEmpty() || stack.getCount() > 127 || stack.hasTag()
                    || ((stack.getItem().isDamageable(stack) || stack.getItem().shouldOverrideMultiplayerNbt()) && stack.getShareTag() != null)
                    || stack.serializeNBT().contains("ForgeCaps")) return null;
            return new Stack(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getCount());
        }
        boolean available() { return BuiltInRegistries.ITEM.containsKey(item); }
        ItemStack bind() { return new ItemStack(BuiltInRegistries.ITEM.getOptional(item).orElseThrow(), count); }
        void write(FriendlyByteBuf out) { out.writeResourceLocation(item); out.writeVarInt(count); }
        static Stack read(FriendlyByteBuf in) {
            var item = in.readResourceLocation();
            int count = in.readVarInt();
            if (count < 1 || count > 127) throw new IllegalArgumentException("Invalid static stack count");
            return new Stack(item, count);
        }
    }

    private record Row(ResourceLocation id, Kind kind, String group, List<Stack> input, Stack result,
                       CookingBookCategory category, float experience, int time, int inputCount, Stack secondary, double chance) {
        static Row tryCapture(Recipe<?> recipe) {
            try {
                return capture(recipe);
            } catch (RuntimeException | LinkageError unavailable) {
                // Mod item capabilities may require a world to serialize. Keep the recipe live.
                return null;
            }
        }

        private static Row capture(Recipe<?> recipe) {
            Kind found = null;
            for (Kind kind : KINDS) if (kind.accepts(recipe)) { found = kind; break; }
            if (found == null) return null;
            if (found == Kind.SAW) return Sawmill.capture(recipe);
            var ingredient = recipe.getIngredients().get(0);
            var input = variants(ingredient);
            Stack result = Stack.capture(recipe.getResultItem(RegistryAccess.EMPTY));
            if (input == null || result == null) return null;
            if (recipe instanceof AbstractCookingRecipe cooking) {
                return new Row(recipe.getId(), found, recipe.getGroup(), input, result,
                        cooking.category(), cooking.getExperience(), cooking.getCookingTime(), 1, null, 0);
            }
            int amount = found == Kind.WOODCUT ? Woodcutter.amount(recipe) : 1;
            return new Row(recipe.getId(), found, recipe.getGroup(), input, result, CookingBookCategory.MISC, 0, 0, amount, null, 0);
        }

        static List<Stack> variants(Ingredient ingredient) {
            if (ingredient.getClass() != Ingredient.class || !ingredient.isVanilla()) return null;
            var items = ingredient.getItems();
            if (items.length > MAX_VARIANTS) return null;
            var input = new ArrayList<Stack>(items.length);
            for (var item : items) {
                Stack stack = Stack.capture(item);
                if (stack == null) return null;
                input.add(stack);
            }
            return List.copyOf(input);
        }

        boolean matches(Recipe<?> recipe) {
            return kind.accepts(recipe) && equals(tryCapture(recipe));
        }

        boolean available() {
            return (kind.optionalSerializer == null || ModList.get().isLoaded(kind.optionalSerializer.getNamespace()))
                    && result.available() && (secondary == null || secondary.available()) && input.stream().allMatch(Stack::available);
        }

        Recipe<?> bind() {
            var ingredient = Ingredient.of(input.stream().map(Stack::bind));
            var output = result.bind();
            return switch (kind) {
                case CUT -> new StonecutterRecipe(id, group, ingredient, output);
                case SMELT -> new SmeltingRecipe(id, group, category, ingredient, output, experience, time);
                case BLAST -> new BlastingRecipe(id, group, category, ingredient, output, experience, time);
                case SMOKE -> new SmokingRecipe(id, group, category, ingredient, output, experience, time);
                case WOODCUT -> Woodcutter.bind(id, group, ingredient, output, inputCount);
                case SAW -> Sawmill.bind(id, ingredient, inputCount, output, secondary == null ? ItemStack.EMPTY : secondary.bind(), chance);
                case CAMPFIRE -> new CampfireCookingRecipe(id, group, category, ingredient, output, experience, time);
            };
        }

        void write(FriendlyByteBuf out) {
            out.writeResourceLocation(id); out.writeEnum(kind); out.writeUtf(group);
            out.writeCollection(input, (b, stack) -> stack.write(b));
            result.write(out);
            out.writeEnum(category); out.writeFloat(experience); out.writeVarInt(time);
            if (kind == Kind.WOODCUT || kind == Kind.SAW) out.writeVarInt(inputCount);
            if (kind == Kind.SAW) {
                out.writeBoolean(secondary != null);
                if (secondary != null) secondary.write(out);
                out.writeDouble(chance);
            }
        }

        static Row read(FriendlyByteBuf in) {
            var id = in.readResourceLocation();
            var kind = in.readEnum(Kind.class);
            var group = in.readUtf();
            int n = in.readVarInt();
            if (n < 0 || n > MAX_VARIANTS) throw new IllegalArgumentException("Invalid ingredient count");
            var inputs = new ArrayList<Stack>(n);
            for (int i = 0; i < n; i++) inputs.add(Stack.read(in));
            var result = Stack.read(in);
            var category = in.readEnum(CookingBookCategory.class);
            float experience = in.readFloat();
            int time = in.readVarInt();
            int amount = kind == Kind.WOODCUT || kind == Kind.SAW ? in.readVarInt() : 1;
            Stack secondary = kind == Kind.SAW && in.readBoolean() ? Stack.read(in) : null;
            double chance = kind == Kind.SAW ? in.readDouble() : 0;
            return new Row(id, kind, group, List.copyOf(inputs), result, category, experience, time, amount, secondary, chance);
        }
    }

    // Isolate optional mod class resolution from vanilla-only installations.
    private static final class Woodcutter {
        static int amount(Recipe<?> recipe) {
            return ((net.joefoxe.hexerei.data.recipes.WoodcutterRecipe) recipe).ingredientCount;
        }
        static Recipe<?> bind(ResourceLocation id, String group, Ingredient ingredient, ItemStack result, int count) {
            return new net.joefoxe.hexerei.data.recipes.WoodcutterRecipe(id, group, ingredient, result, count);
        }
    }

    private static final class Sawmill {
        static Row capture(Recipe<?> recipe) {
            var saw = (mekanism.common.recipe.impl.SawmillIRecipe) recipe;
            if (!(saw.getInput() instanceof mekanism.common.recipe.ingredient.creator.ItemStackIngredientCreator.SingleItemStackIngredient single)) return null;
            var input = Row.variants(single.getInputRaw());
            var main = saw.getMainOutputDefinition();
            var extras = saw.getSecondaryOutputDefinition();
            if (input == null || main.size() != 1 || extras.size() > 1) return null;
            var result = Stack.capture(main.get(0));
            var secondary = extras.isEmpty() ? null : Stack.capture(extras.get(0));
            if (result == null || (secondary == null && !extras.isEmpty())) return null;
            return new Row(recipe.getId(), Kind.SAW, "", input, result, CookingBookCategory.MISC,
                    0, 0, single.getAmountRaw(), secondary, saw.getSecondaryChance());
        }
        static Recipe<?> bind(ResourceLocation id, Ingredient input, int count, ItemStack result, ItemStack secondary, double chance) {
            return new mekanism.common.recipe.impl.SawmillIRecipe(id, mekanism.api.recipes.ingredients.creator.IngredientCreatorAccess.item().from(input, count),
                    result, secondary, chance);
        }
    }

    private static final Kind[] KINDS = Kind.values();
}
