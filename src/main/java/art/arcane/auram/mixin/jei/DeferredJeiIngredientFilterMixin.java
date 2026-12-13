package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.creative.CreativeSidebar;
import art.arcane.auram.client.jei.JeiStartWork;
import art.arcane.auram.client.jei.JeiSearchCatalog;
import art.arcane.auram.client.jei.JeiSearchState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.gui.ingredients.IListElementInfo;
import mezz.jei.gui.ingredients.IngredientFilter;
import org.spongepowered.asm.mixin.Mixin;
import mezz.jei.gui.search.IElementSearch;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;

@Pseudo
@Mixin(value = IngredientFilter.class, remap = false)
abstract class DeferredJeiIngredientFilterMixin implements JeiSearchState.Filter {
    @Inject(method = "notifyListenersOfChange", at = @At("TAIL"))
    private void auram$refreshCreativeSidebar(CallbackInfo ci) {
        CreativeSidebar.jeiChanged();
    }

    @Shadow private IElementSearch elementSearch;
    @Unique private long auram$revision;

    @Override public long auram$searchRevision() { return auram$revision; }

    @Inject(method = "invalidateCache", at = @At("HEAD"))
    private void auram$invalidateCreativeSearch(CallbackInfo ci) { auram$revision++; }

    @Inject(method = {"<init>", "rebuildItemFilter"}, at = @At("RETURN"))
    private void auram$publishSearchDocuments(CallbackInfo ci) {
        Runnable ready = this::auram$publish;
        if (JeiStartWork.isExecuting()) JeiStartWork.beforeRuntimePublication(ready);
        else ready.run();
    }

    @Unique private void auram$publish() {
        JeiSearchCatalog.ready((IngredientFilter) (Object) this,
                elementSearch instanceof JeiSearchState.Index index ? index.auram$binding() : null);
    }

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;"))
    private Iterator<IListElementInfo<?>> auram$indexIngredientsInBatches(List<IListElementInfo<?>> list,
                                                                         Operation<Iterator<IListElementInfo<?>>> iterate) {
        if (!JeiStartWork.isExecuting()) return iterate.call(list);
        IngredientFilter filter = (IngredientFilter) (Object) this;
        JeiStartWork.forEach(iterate.call(list), filter::addIngredient);
        return Collections.emptyIterator();
    }
}
