package art.arcane.auram.mixin.arsmagicalegacy.progression;

import art.arcane.auram.compat.ars.ArsAdaptations;
import com.github.minecraftschurlimods.arsmagicalegacy.common.spell.component.Damage;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Damage.class, remap = false)
public class ArsGuardianDamageMixin {
    @WrapOperation(method = "invoke", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean auram$guardianDamage(LivingEntity target, DamageSource source, float amount,
                                         Operation<Boolean> original, @Local(argsOnly = true) LivingEntity caster) {
        return original.call(target, source, ArsAdaptations.guardianDamage(caster, target, amount));
    }
}
