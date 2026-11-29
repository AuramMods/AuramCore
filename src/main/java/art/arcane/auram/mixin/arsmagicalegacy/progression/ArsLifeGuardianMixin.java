package art.arcane.auram.mixin.arsmagicalegacy.progression;

import art.arcane.auram.compat.ars.ArsProgress;
import com.github.minecraftschurlimods.arsmagicalegacy.common.entity.LifeGuardian;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LifeGuardian.class, remap = false)
public class ArsLifeGuardianMixin {
    @WrapOperation(method = "aiStep", remap = true, at = @At(value = "INVOKE",
            target = "Lcom/github/minecraftschurlimods/arsmagicalegacy/common/entity/LifeGuardian;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean auram$creditMinionKill(LifeGuardian guardian, DamageSource source, float damage,
                                          Operation<Boolean> original, @Local LivingEntity minion) {
        boolean alive = guardian.isAlive();
        boolean hurt = original.call(guardian, source, damage);
        if (hurt && alive && guardian.isDeadOrDying() && minion.getKillCredit() instanceof ServerPlayer player) {
            ArsProgress.guardianDefeated(player, guardian);
        }
        return hurt;
    }
}
