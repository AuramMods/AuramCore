package art.arcane.auram.mixin.impact;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Ravager.class)
abstract class PlayerRavagerMotionMixin {
    @WrapWithCondition(method = "strongKnockback", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;push(DDD)V"))
    private boolean auram$skipPlayerRoarImpulse(Entity target, double x, double y, double z) {
        return !(target instanceof Player);
    }
}
