package art.arcane.auram.mixin.impact;

import art.arcane.auram.tweak.PlayerDamageMotion;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin({IronGolem.class, Hoglin.class, Zoglin.class})
abstract class PlayerLaunchAttackMixin {
    @WrapMethod(method = "doHurtTarget")
    private boolean auram$preservePlayerMotion(Entity target, Operation<Boolean> original) {
        if (!(target instanceof Player player)) return original.call(target);
        // These attacks launch their target after the damage call has returned.
        var motion = new PlayerDamageMotion.Snapshot(player);
        try {
            return original.call(target);
        } finally {
            motion.restore(player);
        }
    }
}
