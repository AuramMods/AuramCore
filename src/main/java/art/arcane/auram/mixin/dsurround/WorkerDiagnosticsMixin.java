package art.arcane.auram.mixin.dsurround;

import art.arcane.auram.client.audio.WorkerTiming;
import com.llamalad7.mixinextras.sugar.Local;
import org.orecruncher.dsurround.lib.math.LoggingTimerEMA;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "org.orecruncher.dsurround.lib.threading.Worker", remap = false)
abstract class WorkerDiagnosticsMixin {
    @Shadow @Final private String name;
    @Shadow @Final private LoggingTimerEMA timeTrack;
    @Unique private volatile WorkerTiming auram$timing;

    @Inject(method = "run", at = @At(value = "INVOKE",
            target = "Lorg/orecruncher/dsurround/lib/math/LoggingTimerEMA;toString()Ljava/lang/String;"), cancellable = true)
    private void auram$publishTiming(CallbackInfo ci, @Local(ordinal = 0) long sleepTime) {
        auram$timing = new WorkerTiming(timeTrack.getMSecs(), sleepTime);
        ci.cancel();
    }

    /**
     * @author cyberpwn
     * @reason Format the last completed sample only when a diagnostics reader asks for it.
     */
    @Overwrite
    public String getDiagnosticString() {
        WorkerTiming timing = auram$timing;
        return timing == null ? "" : timing.describe(name);
    }
}
