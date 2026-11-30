package art.arcane.auram.mixin.adventuring;

import art.arcane.auram.compat.terramity.AdventuringAdaptations;
import art.arcane.auram.compat.terramity.AdventuringProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
        "net.mcreator.terramity.procedures.TempoBuffProcedure",
        "net.mcreator.terramity.procedures.DefenseBuffProcedure",
        "net.mcreator.terramity.procedures.OceanusBuffProcedure",
        "net.mcreator.terramity.procedures.RejuvenationBuffProcedure",
        "net.mcreator.terramity.procedures.IncombustibilityBuffProcedure",
        "net.mcreator.terramity.procedures.ResilienceBuffProcedure",
        "net.mcreator.terramity.procedures.PerceptionBuffProcedure",
        "net.mcreator.terramity.procedures.GoodFortuneBuffProcedure"
}, remap = false)
public abstract class MusicSupportMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z",
            remap = true))
    private static boolean auram$extendAdventuringSupport(LivingEntity actor, MobEffectInstance effect,
                                                          Operation<Boolean> original) {
        if (!(actor instanceof ServerPlayer player) || !effect.getEffect().isBeneficial() || effect.getDuration() <= 0)
            return original.call(actor, effect);
        int percent = AdventuringAdaptations.benefit(player, AdventuringAdaptations.Perk.MUSIC);
        if (percent > 0) {
            int duration = (int) Math.min(Integer.MAX_VALUE, (long) effect.getDuration() * (100 + percent) / 100);
            effect = new MobEffectInstance(effect.getEffect(), duration, effect.getAmplifier(),
                    effect.isAmbient(), effect.isVisible(), effect.showIcon());
        }
        boolean applied = original.call(actor, effect);
        if (applied) {
            var key = BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect());
            AdventuringProgress.work(player, "music/effect/" + key, 12, "ocarina", 2, 18);
            AdventuringProgress.mark(player, "music/support");
        }
        return applied;
    }
}
