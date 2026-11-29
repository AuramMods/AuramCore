package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.hud.HudPaint;
import art.arcane.auram.client.adapt.AdaptDarkPalette;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = HudPaint.class, remap = false)
abstract class AdaptHudPaintMixin {
    @Inject(method = "inked", at = @At("HEAD"), cancellable = true)
    private static void auram$brightSkillInk(int color, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(AdaptDarkPalette.accent(color));
    }

    @ModifyConstant(method = "paper", constant = @Constant(intValue = 0xff5a3e26))
    private static int auram$slipEdge(int color) {
        return AdaptDarkPalette.BORDER;
    }

    @ModifyConstant(method = "inkBar", constant = @Constant(intValue = 0x705a3e26))
    private static int auram$slipTrack(int color) {
        return AdaptDarkPalette.TRACK;
    }
}
