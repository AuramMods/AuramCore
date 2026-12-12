package art.arcane.auram.mixin.tt20;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Pseudo
@Mixin(targets = "net.snackbag.tt20.util.TPSCalculator", remap = false)
abstract class TpsCalculatorMixin {
    @Shadow @Final private List<Double> tpsHistory;
    @Unique private volatile double auram$averageTps = 0.1;

    @Inject(method = "addToHistory(D)V", at = @At("RETURN"), require = 1)
    private void auram$publishAverage(double sample, CallbackInfo ci) {
        auram$averageTps = tpsHistory.stream().mapToDouble(Double::doubleValue).average().orElse(0.1);
    }

    /**
     * @author Auram
     * @reason Read the compensated average of the last completed history update.
     */
    @Overwrite
    public double getAverageTPS() {
        return auram$averageTps;
    }
}
