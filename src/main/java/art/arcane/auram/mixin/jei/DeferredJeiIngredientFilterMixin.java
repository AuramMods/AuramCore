package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiStartWork;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.gui.ingredients.IListElementInfo;
import mezz.jei.gui.ingredients.IngredientFilter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;

@Pseudo
@Mixin(value = IngredientFilter.class, remap = false)
abstract class DeferredJeiIngredientFilterMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;"))
    private Iterator<IListElementInfo<?>> auram$indexIngredientsInBatches(List<IListElementInfo<?>> list,
                                                                         Operation<Iterator<IListElementInfo<?>>> iterate) {
        if (!JeiStartWork.isExecuting()) return iterate.call(list);
        IngredientFilter filter = (IngredientFilter) (Object) this;
        JeiStartWork.batches(list, 32, batch -> batch.forEach(filter::addIngredient));
        return Collections.emptyIterator();
    }
}
