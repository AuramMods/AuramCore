package art.arcane.auram.mixin.adventuring;

import art.arcane.auram.compat.terramity.AdventuringAdaptations;
import art.arcane.auram.compat.terramity.AdventuringProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.mcreator.terramity.procedures.DashAbilityOnKeyPressedProcedure", remap = false)
public abstract class DashCooldownMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z",
            remap = true))
    private static boolean auram$applyDashRecovery(LivingEntity actor, MobEffectInstance effect,
                                                    Operation<Boolean> original) {
        if (!(actor instanceof ServerPlayer player)) return original.call(actor, effect);
        int percent = AdventuringAdaptations.benefit(player, AdventuringAdaptations.Perk.DASH);
        int ticks = effect.getDuration();
        if (percent > 0 && ticks > 0) {
            int reduced = Math.max(1, Math.round(ticks * (100 - percent) / 100f));
            effect = new MobEffectInstance(effect.getEffect(), reduced, effect.getAmplifier(),
                    effect.isAmbient(), effect.isVisible(), effect.showIcon());
        }
        boolean applied = original.call(actor, effect);
        if (applied) AdventuringProgress.work(player, "dash/completed", 12, "dashing", 1, 12);
        return applied;
    }
}
