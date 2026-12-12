package art.arcane.auram.mixin.darkmodeeverywhere;

import art.arcane.adapt.api.client.AdaptClientApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.buuz135.darkmodeeverywhere.ClientProxy", remap = false)
abstract class AdaptOverviewContrastMixin {
    @Inject(method = "isElementNameBlacklisted", at = @At("HEAD"), cancellable = true)
    private static void auram$preserveAdaptPalette(String caller, CallbackInfoReturnable<Boolean> cir) {
        // Preserve the colors computed by Adapt's book and HUD painters.
        if (AdaptClientApi.rendering().active()) cir.setReturnValue(true);
    }
}
