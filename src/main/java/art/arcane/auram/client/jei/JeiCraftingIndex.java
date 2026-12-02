package art.arcane.auram.client.jei;

import art.arcane.auram.Auram;
import art.arcane.auram.join.JoinSnapshots;
import com.mojang.logging.LogUtils;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.library.ingredients.IIngredientSupplier;
import mezz.jei.library.plugins.vanilla.ingredients.ItemStackHelper;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class JeiCraftingIndex {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean ENABLED = !Boolean.getBoolean("auram.join.disableJeiScheduling");
    private static final String FILE = "jei-crafting-index.v2.gz";
    private static final int MAGIC = 0x4A435231;
    private static final int MAX_RECIPES = 150_000;
    private static final int MAX_MEMBERS = 4_000_000;
    private static final int MAX_ONE_SLOT = 4096;

    private static final Map<ResourceLocation, Projection> prepared = new HashMap<>();
    private static CompletableFuture<Map<String, Saved>> onDisk;
    private static Iterator<Map.Entry<String, Saved>> diskEntries;
    private static Iterator<Recipe<?>> snapshotRecipes;
    private static int diskHits;
    private static boolean warm;
    private static boolean dirty;
    private static CompletableFuture<Void> writer = CompletableFuture.completedFuture(null);

    private JeiCraftingIndex() {}

    @SubscribeEvent
    public static void warmAtTitle(TickEvent.RenderTickEvent event) {
        if (!ENABLED || warm || event.phase != TickEvent.Phase.END || !ModList.get().isLoaded("jei")) return;
        var client = Minecraft.getInstance();
        if (client.level != null || client.screen == null || client.getOverlay() != null) return;
        if (onDisk == null) onDisk = CompletableFuture.supplyAsync(JeiCraftingIndex::read, Util.ioPool());
        if (!onDisk.isDone()) return;
        if (diskEntries == null) {
            diskEntries = onDisk.join().entrySet().iterator();
            snapshotRecipes = JoinSnapshots.portableClientRecipes().iterator();
        }

        long deadline = System.nanoTime() + 1_000_000L;
        do {
            if (diskEntries.hasNext()) {
                var entry = diskEntries.next();
                ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
                if (id != null) {
                    Projection projection = entry.getValue().bind();
                    if (projection != null && prepared.putIfAbsent(id, projection) == null) diskHits++;
                }
            } else if (snapshotRecipes.hasNext()) {
                Recipe<?> recipe = snapshotRecipes.next();
                if (recipe instanceof CraftingRecipe crafting && !prepared.containsKey(recipe.getId())) {
                    remember(crafting, RegistryAccess.EMPTY);
                }
            } else {
                warm = true;
                diskEntries = null;
                snapshotRecipes = null;
                onDisk = null;
                LOGGER.info("Prepared {} static JEI crafting lookups at title ({} from disk)", prepared.size(), diskHits);
                saveIfChanged();
                return;
            }
        } while (System.nanoTime() < deadline);
    }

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

    public static final class RecipeBindings {
        private final IIngredientManager manager;
        private final ItemStackHelper helper;
        private final Map<Item, Optional<ITypedIngredient<ItemStack>>> bound = new IdentityHashMap<>();
        private int hits;

        public RecipeBindings(IIngredientManager manager) {
            this.manager = manager;
            var candidate = manager.getIngredientHelper(VanillaTypes.ITEM_STACK);
            helper = candidate.getClass() == ItemStackHelper.class ? (ItemStackHelper) candidate : null;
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
