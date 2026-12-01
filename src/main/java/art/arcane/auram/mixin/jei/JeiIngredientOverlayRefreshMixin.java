package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiIngredientRemoval;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.gui.overlay.IIngredientGridSource;
import mezz.jei.gui.overlay.IngredientGridWithNavigation;
import mezz.jei.gui.overlay.IngredientListOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(value = {IngredientListOverlay.class, IngredientGridWithNavigation.class}, remap = false)
abstract class JeiIngredientOverlayRefreshMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target =
            "Lmezz/jei/gui/overlay/IIngredientGridSource;addSourceListChangedListener("
                    + "Lmezz/jei/gui/overlay/IIngredientGridSource$SourceListChangedListener;)V"))
    private void auram$refreshGridAfterRemoval(IIngredientGridSource source,
                                                IIngredientGridSource.SourceListChangedListener listener,
                                                Operation<Void> original) {
        Runnable refresh = listener::onSourceListChanged;
        IIngredientGridSource.SourceListChangedListener batched = () -> JeiIngredientRemoval.refresh(refresh);
        original.call(source, batched);
    }
}
