package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.theme.PageTone;
import art.arcane.adapt.client.ui.kit.UiTheme;
import art.arcane.auram.client.adapt.AdaptDarkPalette;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = UiTheme.class, remap = false)
abstract class AdaptUiThemeMixin {
    // The other Adapt colour hooks assume the light ramps, so only the light book takes this palette.
    @Inject(method = "of", at = @At("RETURN"), cancellable = true)
    private static void auram$useDarkTheme(PageTone tone, CallbackInfoReturnable<UiTheme> cir) {
        if (tone == PageTone.LIGHT) cir.setReturnValue(AdaptDarkPalette.theme(cir.getReturnValue()));
    }

    @ModifyArg(method = "withAccent", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/kit/UiTheme;<init>(IIIIIIIIIIIIIIIIIIIIIIIIIIIII[I)V"), index = 0)
    private int auram$tintSkillPanel(int panel, @Local(argsOnly = true) int accent) {
        return AdaptDarkPalette.page(accent);
    }
}
