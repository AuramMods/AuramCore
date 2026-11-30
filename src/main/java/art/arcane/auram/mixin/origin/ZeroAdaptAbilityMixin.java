package art.arcane.auram.mixin.origin;

import art.arcane.adapt.api.content.Adaptation;
import art.arcane.adapt.engine.world.AdaptPlayer;
import art.arcane.adapt.platform.entity.PlayerRef;
import art.arcane.auram.compat.adapt.ZeroAdapt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "art.arcane.adapt.engine.adaptation.AdaptationRuntimeGuards", remap = false)
abstract class ZeroAdaptAbilityMixin {
    @Inject(method = "canUse(Lart/arcane/adapt/api/content/Adaptation;Lart/arcane/adapt/engine/world/AdaptPlayer;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void auram$suspendAbility(Adaptation<?> ability, AdaptPlayer player,
                                             CallbackInfoReturnable<Boolean> cir) {
        if (player != null && ZeroAdapt.suspended(player.getPlayer())) cir.setReturnValue(false);
    }

    @Inject(method = "canEvaluateActiveLevel", at = @At("HEAD"), cancellable = true)
    private static void auram$suspendPassiveAbilities(PlayerRef player, boolean allowDead,
                                                      CallbackInfoReturnable<Boolean> cir) {
        if (ZeroAdapt.suspended(player)) cir.setReturnValue(false);
    }
}
