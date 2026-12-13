package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiSearchBinding;
import art.arcane.auram.client.jei.JeiSearchState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.core.search.ISearchStorage;
import mezz.jei.core.search.PrefixInfo;
import mezz.jei.core.search.PrefixedSearchable;
import mezz.jei.gui.ingredients.IListElement;
import mezz.jei.gui.ingredients.IListElementInfo;
import mezz.jei.gui.search.ElementSearch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collection;

@Pseudo
@Mixin(value = ElementSearch.class, remap = false)
abstract class JeiSearchPostingsMixin implements JeiSearchState.Index {
    @Unique private JeiSearchBinding auram$index;

    @Override public JeiSearchBinding auram$binding() {
        if (auram$index == null) auram$index = new JeiSearchBinding();
        return auram$index;
    }

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target =
            "Lmezz/jei/core/search/PrefixInfo;createStorage()Lmezz/jei/core/search/ISearchStorage;"))
    private ISearchStorage<IListElement<?>> auram$bindPostings(PrefixInfo<?, IListElement<?>> prefix,
                                                               Operation<ISearchStorage<IListElement<?>>> original) {
        return auram$binding().storage(prefix.getPrefix(), original.call(prefix));
    }

    @WrapOperation(method = {"add", "addAll"}, at = @At(value = "INVOKE", target =
            "Lmezz/jei/gui/search/ElementSearch;getUid(Lmezz/jei/api/ingredients/ITypedIngredient;Lmezz/jei/api/runtime/IIngredientManager;)Ljava/lang/Object;"))
    private Object auram$rememberLiveUid(ITypedIngredient<?> ingredient, IIngredientManager manager, Operation<Object> original) {
        Object uid = original.call(ingredient, manager);
        auram$binding().identify(ingredient, uid);
        return uid;
    }

    @WrapOperation(method = {"add", "addAll"}, at = @At(value = "INVOKE", target =
            "Lmezz/jei/core/search/PrefixedSearchable;getStrings(Ljava/lang/Object;)Ljava/util/Collection;"))
    private Collection<String> auram$bindField(PrefixedSearchable<IListElementInfo<?>, IListElement<?>> searchable,
                                                Object value, Operation<Collection<String>> original) {
        var info = (IListElementInfo<?>) value;
        return auram$binding().bind(searchable, info, original.call(searchable, value));
    }
}
