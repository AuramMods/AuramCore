package art.arcane.auram.mixin.projecte.economy;

import art.arcane.auram.AuramConfig;
import art.arcane.auram.compat.projecte.StockCollectorTier;
import art.arcane.auram.emc.EmcEconomy;
import moze_intel.projecte.gameObjs.EnumCollectorTier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Collector rates and storage in internal units: stock amount × v(diamond)/8192 × the tier multiplier. */
@Mixin(value = EnumCollectorTier.class, remap = false)
abstract class CollectorTierMixin implements StockCollectorTier {
    @Shadow @Final private long genRate;

    @Override
    public long auram$stockGen() {
        return genRate;
    }

    @Override
    public double auram$tierMultiplier() {
        var server = AuramConfig.SERVER;
        return switch (((EnumCollectorTier) (Object) this).ordinal()) {
            case 0 -> EmcEconomy.multiplier(() -> server.collectorMk1Multiplier.get());
            case 1 -> EmcEconomy.multiplier(() -> server.collectorMk2Multiplier.get());
            default -> EmcEconomy.multiplier(() -> server.collectorMk3Multiplier.get());
        };
    }

    @Inject(method = "getGenRate", at = @At("RETURN"), cancellable = true)
    private void auram$genRate(CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(EmcEconomy.scaledLong(cir.getReturnValueJ(), this::auram$tierMultiplier));
    }

    @Inject(method = "getStorage", at = @At("RETURN"), cancellable = true)
    private void auram$storage(CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(EmcEconomy.scaledLong(cir.getReturnValueJ(), () -> 1.0));
    }
}
