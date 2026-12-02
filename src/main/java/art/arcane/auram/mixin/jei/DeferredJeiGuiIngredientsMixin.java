package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiGuiIngredients;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.api.helpers.IModIdHelper;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.gui.ingredients.IListElementInfo;
import mezz.jei.gui.startup.JeiGuiStarter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Pseudo
@Mixin(value = JeiGuiStarter.class, remap = false)
abstract class DeferredJeiGuiIngredientsMixin {
    @WrapOperation(method = "start", at = @At(value = "INVOKE", target =
            "Lmezz/jei/gui/ingredients/IngredientListElementFactory;createBaseList"
                    + "(Lmezz/jei/api/runtime/IIngredientManager;Lmezz/jei/api/helpers/IModIdHelper;)Ljava/util/List;"))
    private static List<IListElementInfo<?>> auram$usePreparedBaseList(IIngredientManager manager, IModIdHelper modIds,
            Operation<List<IListElementInfo<?>>> original) {
        var prepared = JeiGuiIngredients.prepared();
        return prepared == null ? original.call(manager, modIds) : prepared;
    }
}
