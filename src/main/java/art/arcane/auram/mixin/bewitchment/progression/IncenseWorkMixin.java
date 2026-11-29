package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedAdaptations;
import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.common.Bewitchment", remap = false)
abstract class IncenseWorkMixin {
    @WrapOperation(method = "lambda$onInitialize$11", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;m_7292_(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private static boolean auram$sleptToIncense(LivingEntity sleeper, MobEffectInstance nativeEffect,
                                               Operation<Boolean> apply) {
        int duration = WickedAdaptations.addedDuration(sleeper, WickedAdaptations.Perk.INCENSE, nativeEffect.getDuration());
        var effect = duration == nativeEffect.getDuration() ? nativeEffect : new MobEffectInstance(
                nativeEffect.getEffect(), duration, nativeEffect.getAmplifier(),
                nativeEffect.isAmbient(), nativeEffect.isVisible(), nativeEffect.showIcon());
        boolean applied = apply.call(sleeper, effect);
        if (applied) WickedProgress.work(sleeper, "signs/incense", 17, 2, 28);
        return applied;
    }
}
