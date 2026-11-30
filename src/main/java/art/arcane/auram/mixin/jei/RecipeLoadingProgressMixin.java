package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.launch.ClientLoadingProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "mezz.jei.library.recipes.RecipeManagerInternal", remap = false)
abstract class RecipeLoadingProgressMixin {
    @Inject(method = "addRecipe", at = @At("HEAD"), require = 0)
    private void auram$refreshDuringJei(CallbackInfoReturnable<Boolean> ci) {
        ClientLoadingProgress.refreshWhileLoading();
    }
}
