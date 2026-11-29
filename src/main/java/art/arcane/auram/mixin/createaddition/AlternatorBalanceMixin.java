package art.arcane.auram.mixin.createaddition;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Pseudo
@Mixin(targets = "com.mrh0.createaddition.blocks.alternator.AlternatorBlockEntity", remap = false)
abstract class AlternatorBalanceMixin {
    @ModifyReturnValue(method = "getEnergyProductionRate(I)I", at = @At("RETURN"))
    private static int auram$quadrupleProduction(int production) {
        return (int) Math.min(Integer.MAX_VALUE, 4L * production);
    }

    @ModifyConstant(method = "calculateStressApplied()F", constant = @Constant(floatValue = 256.0F))
    private float auram$quarterStress(float rpmDivisor) {
        // The alternator caches this per-RPM impact before returning it to Create's kinetic network.
        return rpmDivisor * 4.0F;
    }
}
