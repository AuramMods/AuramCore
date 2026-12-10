package art.arcane.auram.mixin.projecte.economy;

import art.arcane.auram.emc.EmcEconomy;
import art.arcane.auram.emc.ScaledEmcFormat;
import art.arcane.auram.emc.core.EmcFormat;
import moze_intel.projecte.PECore;
import moze_intel.projecte.utils.Constants;
import moze_intel.projecte.utils.TransmutationEMCFormatter;
import moze_intel.projecte.utils.text.PELang;
import moze_intel.projecte.utils.text.TextComponentUtil;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.math.BigInteger;

/** The transmutation screen's EMC with postfixes (Million, Billion...) computed on displayed EMC, not units. */
@Mixin(value = TransmutationEMCFormatter.class, remap = false)
abstract class TransmutationFormatterMixin {
    @Inject(method = "formatEMC", at = @At("HEAD"), cancellable = true)
    private static void auram$scaled(Number emc, CallbackInfoReturnable<Component> cir) {
        long precision = EmcEconomy.precision();
        BigInteger units = ScaledEmcFormat.units(emc);
        String whole = units.divide(BigInteger.valueOf(precision)).toString();
        int length = whole.length();
        int splits = (length - 1) / 3;
        if (splits < 4) {
            cir.setReturnValue(TextComponentUtil.getString(EmcFormat.format(units, precision)));
            return;
        }
        int postfix = splits - 4;
        if (postfix > 17) {
            cir.setReturnValue(PELang.EMC_TOO_MUCH.translate());
            return;
        }
        int extra = length % 3;
        double value = extra == 0 ? Double.parseDouble(whole.substring(0, 3) + "." + whole.substring(3, 5))
                : extra == 1 ? Double.parseDouble(whole.charAt(0) + "." + whole.substring(1, 3))
                : Double.parseDouble(whole.substring(0, 2) + "." + whole.substring(2, 4));
        var format = Constants.EMC_FORMATTER instanceof ScaledEmcFormat scaled ? scaled.original() : Constants.EMC_FORMATTER;
        cir.setReturnValue(TextComponentUtil.smartTranslate(Util.makeDescriptionId("emc", PECore.rl("postfix." + postfix)), format.format(value)));
    }
}
