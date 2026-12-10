package art.arcane.auram.mixin.projecte.economy;

import art.arcane.auram.AuramConfig;
import art.arcane.auram.emc.EmcEconomy;
import moze_intel.projecte.gameObjs.EnumRelayTier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = EnumRelayTier.class, remap = false)
abstract class RelayTierMixin {
    @Inject(method = "getChargeRate", at = @At("RETURN"), cancellable = true)
    private void auram$chargeRate(CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(EmcEconomy.scaledLong(cir.getReturnValueJ(), () -> AuramConfig.SERVER.relayMultiplier.get()));
    }

    @Inject(method = "getStorage", at = @At("RETURN"), cancellable = true)
    private void auram$storage(CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(EmcEconomy.scaledLong(cir.getReturnValueJ(), () -> 1.0));
    }
}
