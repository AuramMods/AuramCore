package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiStartWork;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.library.load.registration.RecipeRegistration;
import mezz.jei.library.recipes.RecipeManagerInternal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Pseudo
@Mixin(value = RecipeRegistration.class, remap = false)
abstract class DeferredVanillaRecipeBatchesMixin {
    @WrapOperation(method = "addRecipes", at = @At(value = "INVOKE",
            target = "Lmezz/jei/library/recipes/RecipeManagerInternal;addRecipes(Lmezz/jei/api/recipe/RecipeType;Ljava/util/List;)V"))
    private <T> void auram$indexVanillaRecipesInBatches(RecipeManagerInternal manager, RecipeType<T> type, List<T> recipes,
                                                       Operation<Void> index) {
        if (JeiStartWork.isRegisteringVanillaRecipes()) {
            JeiStartWork.batches(recipes, 32, batch -> index.call(manager, type, batch));
        } else {
            index.call(manager, type, recipes);
        }
    }
}
