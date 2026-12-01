package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiIngredientRemoval;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.library.ingredients.IngredientBlacklistInternal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

import java.util.Collection;

@Pseudo
@Mixin(value = IngredientBlacklistInternal.class, remap = false)
abstract class JeiIngredientRemovalMixin {
    @WrapMethod(method = "onIngredientsRemoved")
    private <T> void auram$batchGridRefresh(IIngredientHelper<T> helper, Collection<ITypedIngredient<T>> removed,
                                          Operation<Void> original) {
        if (removed.size() > 1) {
            JeiIngredientRemoval.run(() -> original.call(helper, removed));
        } else {
            original.call(helper, removed);
        }
    }
}
