package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiCraftingIndex;
import art.arcane.auram.client.jei.JeiStartWork;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.library.ingredients.IIngredientSupplier;
import mezz.jei.library.plugins.vanilla.crafting.CraftingCategoryExtension;
import mezz.jei.library.plugins.vanilla.crafting.CraftingRecipeCategory;
import mezz.jei.library.recipes.RecipeManagerInternal;
import mezz.jei.library.recipes.collect.RecipeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Set;

@Pseudo
@Mixin(value = RecipeManagerInternal.class, remap = false)
abstract class JeiCraftingIndexMixin {
    @Unique private static final boolean AURAM_VERIFY_INDEX = Boolean.getBoolean("auram.join.verifyJeiCraftingIndex");
    @Unique private JeiCraftingIndex.RecipeBindings auram$recipeBindings;

    @Shadow @Final private EnumMap<RecipeIngredientRole, RecipeMap> recipeMaps;
    @Shadow @Final private IIngredientManager ingredientManager;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void auram$attachPreparedLookups(CallbackInfo ci) {
        if (!AURAM_VERIFY_INDEX && JeiStartWork.isExecuting()) auram$bindings().attach(recipeMaps);
    }

    @Unique
    private JeiCraftingIndex.RecipeBindings auram$bindings() {
        if (auram$recipeBindings == null) {
            var bindings = new JeiCraftingIndex.RecipeBindings(ingredientManager);
            auram$recipeBindings = bindings;
            JeiStartWork.beforeRuntimePublication(() -> {
                bindings.finish();
                auram$recipeBindings = null;
            });
        }
        return auram$recipeBindings;
    }

    @WrapOperation(method = "addRecipes", at = @At(value = "INVOKE", target =
            "Lmezz/jei/library/recipes/RecipeManagerInternal;addRecipe(Lmezz/jei/api/recipe/category/IRecipeCategory;Ljava/lang/Object;Ljava/util/Set;)Z"))
    private <T> boolean auram$bindStaticRow(RecipeManagerInternal owner, IRecipeCategory<T> category, T value,
                                           Set<T> hidden, Operation<Boolean> original) {
        if (!AURAM_VERIFY_INDEX && JeiStartWork.isExecuting() && category.getClass() == CraftingRecipeCategory.class
                && category.getRecipeType() == RecipeTypes.CRAFTING && JeiCraftingIndex.supports(value) && !hidden.contains(value)) {
            var recipe = (CraftingRecipe) value;
            var extension = ((JeiCraftingCategoryAccessor) category).auram$extensions().getOptionalRecipeExtension(recipe).orElse(null);
            if (extension != null && extension.getClass() == CraftingCategoryExtension.class
                    && auram$bindings().bind(recipe, Minecraft.getInstance().level.registryAccess(), recipeMaps)) return true;
        }
        return original.call(owner, category, value, hidden);
    }

    @WrapOperation(method = "addRecipe", at = @At(value = "INVOKE", target =
            "Lmezz/jei/library/util/IngredientSupplierHelper;getIngredientSupplier"
                    + "(Ljava/lang/Object;Lmezz/jei/api/recipe/category/IRecipeCategory;"
                    + "Lmezz/jei/api/runtime/IIngredientManager;)Lmezz/jei/library/ingredients/IIngredientSupplier;"))
    private <T> IIngredientSupplier auram$reuseStaticLookup(T recipe, IRecipeCategory<T> category,
            IIngredientManager ingredientManager, Operation<IIngredientSupplier> original) {
        if (!JeiStartWork.isExecuting() || category.getClass() != CraftingRecipeCategory.class || !JeiCraftingIndex.supports(recipe)) {
            return original.call(recipe, category, ingredientManager);
        }
        var crafting = (CraftingRecipe) recipe;
        var extensions = ((JeiCraftingCategoryAccessor) category).auram$extensions();
        var extension = extensions.getOptionalRecipeExtension(crafting).orElse(null);
        if (extension == null || extension.getClass() != CraftingCategoryExtension.class) {
            return original.call(recipe, category, ingredientManager);
        }
        var registries = Minecraft.getInstance().level.registryAccess();
        var cached = auram$bindings().lookup(crafting, registries);
        if (cached != null) {
            if (AURAM_VERIFY_INDEX) {
                var stock = original.call(recipe, category, ingredientManager);
                for (var role : RecipeIngredientRole.values()) {
                    if (!auram$indexedItems(cached, role).equals(auram$indexedItems(stock, role))) {
                        throw new IllegalStateException("JEI crafting lookup mismatch for " + crafting.getId() + " in " + role);
                    }
                }
            }
            return cached;
        }
        var stock = original.call(recipe, category, ingredientManager);
        if (stock != null) JeiCraftingIndex.remember(crafting, registries);
        return stock;
    }

    @Unique
    private static Set<Item> auram$indexedItems(IIngredientSupplier supplier, RecipeIngredientRole role) {
        if (supplier == null) throw new IllegalStateException("JEI returned no stock ingredient supplier");
        Set<Item> items = new HashSet<>();
        for (var ingredient : supplier.getIngredients(role)) {
            if (!(ingredient.getIngredient() instanceof ItemStack stack) || stack.hasTag()) {
                throw new IllegalStateException("Unsupported ingredient in a cached JEI lookup");
            }
            items.add(stack.getItem());
        }
        return items;
    }
}
