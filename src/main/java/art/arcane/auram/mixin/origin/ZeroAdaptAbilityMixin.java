package art.arcane.auram.mixin.origin;

import art.arcane.adapt.api.ability.AbilityContext;
import art.arcane.adapt.api.ability.AbilityUseDecision;
import art.arcane.adapt.engine.ability.internal.AbilityUsePolicyGateway;
import art.arcane.auram.compat.adapt.ZeroAdapt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AbilityUsePolicyGateway.class, remap = false)
abstract class ZeroAdaptAbilityMixin {
    @Inject(method = "evaluate", at = @At("HEAD"), cancellable = true)
    private void auram$suspendAbility(AbilityContext context, CallbackInfoReturnable<AbilityUseDecision> cir) {
        if (context != null && ZeroAdapt.suspended(context.player())) {
            cir.setReturnValue(AbilityUseDecision.deny("Adaptations are dormant in Zero"));
        }
    }
}
