package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiStartWork;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.vanilla.IJeiFuelingRecipe;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.common.platform.Services;
import mezz.jei.library.plugins.vanilla.VanillaPlugin;
import mezz.jei.library.plugins.vanilla.cooking.fuel.FuelingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Pseudo
@Mixin(value = VanillaPlugin.class, remap = false)
abstract class DeferredJeiVanillaRecipesMixin {
    @WrapOperation(method = "registerRecipes", at = @At(value = "INVOKE", target =
            "Lmezz/jei/library/plugins/vanilla/cooking/fuel/FuelRecipeMaker;getFuelRecipes"
                    + "(Lmezz/jei/api/runtime/IIngredientManager;)Ljava/util/List;"))
    private List<IJeiFuelingRecipe> auram$scanFuelsAcrossFrames(IIngredientManager ingredients,
                                                              Operation<List<IJeiFuelingRecipe>> original) {
        if (!JeiStartWork.isBatchingRecipeRegistration()) return original.call(ingredients);
        var recipes = new ArrayList<IJeiFuelingRecipe>();
        var helper = Services.PLATFORM.getItemStackHelper();
        JeiStartWork.forEach(ingredients.getAllItemStacks().iterator(), stack -> {
            int ticks = helper.getBurnTime(stack);
            if (ticks > 0) recipes.add(new FuelingRecipe(List.of(stack), ticks));
        });
        JeiStartWork.later(() -> recipes.sort(Comparator.comparingInt(IJeiFuelingRecipe::getBurnTime)));
        return recipes;
    }

    @WrapOperation(method = "registerRecipes", slice = @Slice(
            from = @At(value = "FIELD", target = "Lmezz/jei/api/constants/RecipeTypes;FUELING:Lmezz/jei/api/recipe/RecipeType;"),
            to = @At(value = "FIELD", target = "Lmezz/jei/api/constants/RecipeTypes;SMITHING:Lmezz/jei/api/recipe/RecipeType;")),
            at = @At(value = "INVOKE", target =
                    "Lmezz/jei/api/registration/IRecipeRegistration;addRecipes(Lmezz/jei/api/recipe/RecipeType;Ljava/util/List;)V"),
            require = 2)
    private <T> void auram$registerAfterPreparation(IRecipeRegistration registration, RecipeType<T> type,
                                                    List<T> recipes, Operation<Void> submit) {
        if (JeiStartWork.isBatchingRecipeRegistration()) {
            JeiStartWork.enqueueBatchedRecipeRegistration(() -> submit.call(registration, type, recipes));
        } else {
            submit.call(registration, type, recipes);
        }
    }
}
