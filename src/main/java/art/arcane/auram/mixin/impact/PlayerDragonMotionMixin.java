package art.arcane.auram.mixin.impact;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Ender Trigon replaces knockBack at the default priority and still calls Entity.push.
@Mixin(value = EnderDragon.class, priority = 1100)
abstract class PlayerDragonMotionMixin {
    @WrapWithCondition(method = "knockBack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;push(DDD)V"))
    private boolean auram$skipPlayerWingImpulse(Entity target, double x, double y, double z) {
        return !(target instanceof Player);
    }
}
