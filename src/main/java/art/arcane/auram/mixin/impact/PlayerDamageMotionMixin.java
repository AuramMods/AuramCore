package art.arcane.auram.mixin.impact;

import art.arcane.auram.tweak.PlayerDamageMotion;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LivingEntity.class)
abstract class PlayerDamageMotionMixin {
    @WrapMethod(method = "hurt")
    private boolean auram$preservePlayerMotion(DamageSource source, float amount, Operation<Boolean> original) {
        if (!((Object) this instanceof Player player)) return original.call(source, amount);
        var motion = new PlayerDamageMotion.Snapshot(player);
        try {
            return original.call(source, amount);
        } finally {
            motion.restore(player);
        }
    }
}
