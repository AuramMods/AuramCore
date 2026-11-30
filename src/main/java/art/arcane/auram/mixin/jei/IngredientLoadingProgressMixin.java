package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.launch.ClientLoadingProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "mezz.jei.gui.ingredients.IngredientFilter", remap = false)
abstract class IngredientLoadingProgressMixin {
    @Inject(method = "addIngredient", at = @At("HEAD"), require = 0)
    private void auram$refreshDuringJei(CallbackInfo ci) {
        ClientLoadingProgress.refreshWhileLoading();
    }
}
