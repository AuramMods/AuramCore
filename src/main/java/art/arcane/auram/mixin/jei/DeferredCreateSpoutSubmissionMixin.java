package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiStartWork;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.compat.jei.category.SpoutCategory;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeRegistration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Pseudo
@Mixin(value = CreateRecipeCategory.class, remap = false)
abstract class DeferredCreateSpoutSubmissionMixin {
    @WrapOperation(method = "registerRecipes", at = @At(value = "INVOKE", target =
            "Lmezz/jei/api/registration/IRecipeRegistration;addRecipes(Lmezz/jei/api/recipe/RecipeType;Ljava/util/List;)V"))
    private <T> void auram$submitAfterFillingScan(IRecipeRegistration registration, RecipeType<T> type,
                                                  List<T> recipes, Operation<Void> submit) {
        if ((Object) this instanceof SpoutCategory && JeiStartWork.isBatchingRecipeRegistration()) {
            JeiStartWork.enqueueBatchedRecipeRegistration(() -> submit.call(registration, type, recipes));
        } else {
            submit.call(registration, type, recipes);
        }
    }
}
