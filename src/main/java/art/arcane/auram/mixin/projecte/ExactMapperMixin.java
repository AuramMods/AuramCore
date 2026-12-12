package art.arcane.auram.mixin.projecte;

import moze_intel.projecte.api.mapper.arithmetic.IValueArithmetic;
import moze_intel.projecte.emc.EMCMappingHandler;
import moze_intel.projecte.emc.arithmetic.FullBigFractionArithmetic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = EMCMappingHandler.class, remap = false)
abstract class ExactMapperMixin {
    @ModifyArg(method = "map", at = @At(value = "INVOKE", target =
            "Lmoze_intel/projecte/emc/SimpleGraphMapper;<init>(Lmoze_intel/projecte/api/mapper/arithmetic/IValueArithmetic;)V"), index = 0)
    private static IValueArithmetic<?> auram$useExactArithmetic(IValueArithmetic<?> original) {
        return new FullBigFractionArithmetic();
    }
}
