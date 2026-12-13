package art.arcane.auram.client.jei;

import com.mojang.logging.LogUtils;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.vanilla.IVanillaRecipeFactory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.library.plugins.vanilla.VanillaPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PreparedJeiPlugins {
    private static final boolean ENABLED = !Boolean.getBoolean("auram.join.disableJeiScheduling");
    private static final String AE2 = "appeng.integration.modules.jei.JEIPlugin";
    private static final String ENCHANTS = "net.yiran.jei_enchants.jei.JeiEnchantsPlugin";
    // Only these callbacks are world-independent. In particular, the Create callbacks use
    // registered category instances and Tinkers' catalyst callback queries live tags/recipes.
    private static WeakReference<List<IModPlugin>> discovered = new WeakReference<>(null);
    private static Map<String, List<Catalyst>> catalysts = Map.of();
    private static List<Enchantments> recipes = List.of();
    private static boolean ready;

    private PreparedJeiPlugins() {}

    public static void discover(List<IModPlugin> plugins) {
        discovered = new WeakReference<>(plugins);
        invalidate();
    }

    public static void invalidate() {
        ready = false;
        catalysts = Map.of();
        recipes = List.of();
        JeiCraftingIndex.invalidate();
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof TitleScreen) prepare();
    }

    public static void prepare() {
        var plugins = discovered.get();
        if (!ENABLED || ready || plugins == null || Minecraft.getInstance().level != null) return;
        JeiCraftingIndex.prepare();
        Map<String, List<Catalyst>> collected = new HashMap<>();
        for (IModPlugin plugin : plugins) {
            String name = plugin.getClass().getName();
            if (plugin.getClass() != VanillaPlugin.class && !name.equals(AE2)) continue;
            try {
                var capture = new CatalystCapture();
                plugin.registerRecipeCatalysts(capture);
                collected.put(name, List.copyOf(capture.rows));
            } catch (RuntimeException | LinkageError ex) {
                LogUtils.getLogger().debug("JEI will register {} catalysts with the connection", name, ex);
            }
        }
        for (IModPlugin plugin : plugins) {
            if (!plugin.getClass().getName().equals(ENCHANTS)) continue;
            try {
                var capture = new RecipeCapture();
                plugin.registerRecipes(capture);
                recipes = List.copyOf(capture.rows);
            } catch (RuntimeException | LinkageError ex) {
                LogUtils.getLogger().debug("JEI will register enchantments with the connection", ex);
            }
        }
        catalysts = Map.copyOf(collected);
        ready = true;
    }

    public static boolean bindCatalysts(IModPlugin plugin, IRecipeCatalystRegistration registry) {
        var rows = catalysts.get(plugin.getClass().getName());
        if (rows == null) return false;
        // Resolve the whole group before submitting anything. A removed registry name takes
        // the original callback at its normal position without duplicating a partial bind.
        List<ItemStack> stacks = new ArrayList<>(rows.size());
        for (var row : rows) {
            var item = ForgeRegistries.ITEMS.getValue(row.item);
            if (item == null || !ForgeRegistries.ITEMS.containsKey(row.item)) return false;
            ItemStack stack = row.data == null ? item.getDefaultInstance() : ItemStack.of(row.data.copy());
            if (stack.isEmpty() || stack.getItem() != item) return false;
            stacks.add(stack);
        }
        for (int i = 0; i < rows.size(); i++) {
            registry.addRecipeCatalyst(stacks.get(i), rows.get(i).category);
        }
        return true;
    }

    public static boolean bindRecipes(IModPlugin plugin, IRecipeRegistration registry) {
        if (!plugin.getClass().getName().equals(ENCHANTS) || recipes.isEmpty()) return false;
        var live = List.copyOf(ForgeRegistries.ENCHANTMENTS.getValues());
        for (var row : recipes) {
            if (row.ids.size() != live.size()) return false;
            for (int i = 0; i < live.size(); i++) {
                if (!row.ids.get(i).equals(ForgeRegistries.ENCHANTMENTS.getKey(live.get(i)))) return false;
            }
        }
        for (var row : recipes) registry.addRecipes(row.category, live);
        return true;
    }

    // The private NBT is copied before passing it to any decoder. No mutable game stack
    // or JEI ingredient handle survives a connection.
    private record Catalyst(RecipeType<?> category, ResourceLocation item, CompoundTag data) {}
    private record Enchantments(RecipeType<Enchantment> category, List<ResourceLocation> ids) {}

    private static final class CatalystCapture implements IRecipeCatalystRegistration {
        final List<Catalyst> rows = new ArrayList<>();

        @Override public IIngredientManager getIngredientManager() { throw new UnsupportedOperationException(); }
        @Override public IJeiHelpers getJeiHelpers() { throw new UnsupportedOperationException(); }

        @Override
        public void addRecipeCatalysts(RecipeType<?> type, ItemLike... items) {
            for (var item : items) rows.add(new Catalyst(type, ForgeRegistries.ITEMS.getKey(item.asItem()), null));
        }

        @Override
        public <T> void addRecipeCatalysts(RecipeType<?> type, IIngredientType<T> ingredientType, List<T> items) {
            for (var item : items) addRecipeCatalyst(ingredientType, item, type);
        }

        @Override
        public <T> void addRecipeCatalyst(IIngredientType<T> type, T ingredient, RecipeType<?>... categories) {
            if (type != VanillaTypes.ITEM_STACK || !(ingredient instanceof ItemStack stack) || stack.isEmpty()) {
                throw new UnsupportedOperationException();
            }
            var data = stack.serializeNBT();
            for (var category : categories) rows.add(new Catalyst(category, ForgeRegistries.ITEMS.getKey(stack.getItem()), data));
        }
    }

    private static final class RecipeCapture implements IRecipeRegistration {
        final List<Enchantments> rows = new ArrayList<>();

        @Override public IIngredientManager getIngredientManager() { throw new UnsupportedOperationException(); }
        @Override public IJeiHelpers getJeiHelpers() { throw new UnsupportedOperationException(); }
        @Override public IVanillaRecipeFactory getVanillaRecipeFactory() { throw new UnsupportedOperationException(); }

        @Override
        @SuppressWarnings("unchecked")
        public <T> void addRecipes(RecipeType<T> type, List<T> values) {
            if (type.getRecipeClass() != Enchantment.class) throw new UnsupportedOperationException();
            var ids = values.stream().map(Enchantment.class::cast).map(ForgeRegistries.ENCHANTMENTS::getKey).toList();
            rows.add(new Enchantments((RecipeType<Enchantment>) type, List.copyOf(ids)));
        }

        @Override public <T> void addIngredientInfo(T v, IIngredientType<T> t, Component... c) { throw new UnsupportedOperationException(); }
        @Override public <T> void addIngredientInfo(List<T> v, IIngredientType<T> t, Component... c) { throw new UnsupportedOperationException(); }
    }
}
