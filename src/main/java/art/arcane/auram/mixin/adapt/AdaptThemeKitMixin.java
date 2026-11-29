package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.theme.ThemeKit;
import art.arcane.auram.client.adapt.AdaptDarkPalette;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ThemeKit.class, remap = false)
abstract class AdaptThemeKitMixin {
    @Inject(method = "color(C)I", at = @At("RETURN"), cancellable = true)
    private void auram$darkenWash(char role, CallbackInfoReturnable<Integer> cir) {
        if (role == '4') cir.setReturnValue(AdaptDarkPalette.margin(((ThemeKit) (Object) this).color('p')));
    }
}
