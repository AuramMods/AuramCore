package art.arcane.auram.mixin.projecte.economy;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moze_intel.projecte.emc.nbt.processor.DamageProcessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * ProjectE values a damageable item at {@code emc x (maxDamage - damage + 1) / maxDamage}, so an undamaged item is
 * worth one durability point more than its mapped value: craft a flask (8 uses) and it burns for 9/8 of its price, a
 * Tinkers slime helmet (max damage 1) for twice. The computed economy prices the undamaged item exactly; this makes
 * the processor scale by remaining durability, {@code (maxDamage - damage) / maxDamage}.
 */
@Mixin(value = DamageProcessor.class, remap = false)
abstract class DamageProcessorMixin {
    @WrapOperation(method = "recalculateEMC", at = @At(value = "INVOKE", target = "Ljava/lang/Math;addExact(II)I"))
    private int auram$remainingDurability(int remaining, int one, Operation<Integer> original) {
        return remaining;
    }
}
