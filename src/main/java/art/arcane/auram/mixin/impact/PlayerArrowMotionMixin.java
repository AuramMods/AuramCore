package art.arcane.auram.mixin.impact;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractArrow.class)
abstract class PlayerArrowMotionMixin {
    @WrapWithCondition(method = "onHitEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private boolean auram$skipPlayerPunchImpulse(LivingEntity target, double x, double y, double z) {
        return !(target instanceof Player);
    }
}
