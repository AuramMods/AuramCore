package art.arcane.auram.smoke.mixin;

import art.arcane.auram.smoke.WorldLoadClientCapture;
import mezz.jei.api.runtime.IJeiRuntime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "mezz.jei.common.Internal", remap = false)
abstract class JeiRuntimeReadyMixin {
    @Inject(method = "setRuntime", at = @At("RETURN"))
    private static void auram$markJeiReady(IJeiRuntime runtime, CallbackInfo ci) {
        if (runtime != null) WorldLoadClientCapture.jeiReady();
    }
}
