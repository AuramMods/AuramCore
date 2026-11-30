package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.localization.AdaptLanguage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AdaptLanguage.class, remap = false)
abstract class AdaptLanguageHotloadMixin {
    @Inject(method = "applyUpstream", at = @At("HEAD"), cancellable = true)
    private static void auram$deferUpstreamLanguageChanges(CallbackInfo ci) {
        ci.cancel();
    }

    @Redirect(method = "completeConfiguredInstall", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/localization/AdaptLanguage;runGlobal(Ljava/lang/Runnable;)Z"))
    private static boolean auram$deferInstalledLanguage(Runnable reload) {
        return false;
    }
}
