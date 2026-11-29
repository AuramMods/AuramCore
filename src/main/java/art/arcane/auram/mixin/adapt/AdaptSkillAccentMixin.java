package art.arcane.auram.mixin.adapt;

import art.arcane.auram.client.adapt.AdaptDarkPalette;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "art.arcane.adapt.client.screen.Palette", remap = false)
abstract class AdaptSkillAccentMixin {
    @Inject(method = "accent", at = @At("HEAD"), cancellable = true)
    private static void auram$useLightSkillInk(int rgb, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(AdaptDarkPalette.accent(rgb));
    }
}
