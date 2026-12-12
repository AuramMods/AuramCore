package art.arcane.auram.mixin.projecte;

import art.arcane.auram.AuramConfig;
import moze_intel.projecte.emc.generator.BigFractionToLongGenerator;
import moze_intel.projecte.shaded.org.apache.commons.math3.fraction.BigFraction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.math.BigInteger;

@Mixin(value = BigFractionToLongGenerator.class, remap = false)
abstract class PublishPrecisionMixin {
    @Redirect(method = "generateValues", at = @At(value = "INVOKE", target =
            "Lmoze_intel/projecte/shaded/org/apache/commons/math3/fraction/BigFraction;longValue()J"), require = 2)
    private long auram$quantize(BigFraction value) {
        BigInteger units = value.getNumerator().multiply(BigInteger.valueOf(AuramConfig.SERVER.emcScale.get()))
                .divide(value.getDenominator());
        return units.signum() > 0 && units.bitLength() < 64 ? units.longValueExact() : 0;
    }
}
