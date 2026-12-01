package art.arcane.auram.mixin.impact;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Explosion.class)
abstract class PlayerExplosionMotionMixin {
    @WrapOperation(method = "explode", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/enchantment/ProtectionEnchantment;getExplosionKnockbackAfterDampener(Lnet/minecraft/world/entity/LivingEntity;D)D"))
    private double auram$zeroPlayerBlastImpulse(LivingEntity entity, double strength, Operation<Double> original) {
        // Vanilla uses this strength for both server motion and the explosion packet.
        return entity instanceof Player ? 0.0 : original.call(entity, strength);
    }
}
