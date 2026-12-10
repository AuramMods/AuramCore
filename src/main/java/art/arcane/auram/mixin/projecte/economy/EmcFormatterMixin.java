package art.arcane.auram.mixin.projecte.economy;

import art.arcane.auram.emc.ScaledEmcFormat;
import moze_intel.projecte.utils.Constants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.text.NumberFormat;

@Mixin(value = Constants.class, remap = false)
abstract class EmcFormatterMixin {
    @Inject(method = "getFormatter", at = @At("RETURN"), cancellable = true)
    private static void auram$scaledFormatter(CallbackInfoReturnable<NumberFormat> cir) {
        cir.setReturnValue(new ScaledEmcFormat(cir.getReturnValue()));
    }
}
