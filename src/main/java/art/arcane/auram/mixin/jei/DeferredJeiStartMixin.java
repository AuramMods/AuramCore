package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiStartWork;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "mezz.jei.forge.startup.StartEventObserver", remap = false)
abstract class DeferredJeiStartMixin {
    @Shadow @Final private Runnable stopRunnable;
    @Unique private boolean auram$startInvoked;

    @WrapOperation(method = "transitionState", at = @At(value = "INVOKE", target = "Ljava/lang/Runnable;run()V", ordinal = 1))
    private void auram$startAfterFirstFrame(Runnable start, Operation<Void> run) {
        Runnable begin = () -> {
            auram$startInvoked = true;
            run.call(start);
        };
        if (!JeiStartWork.schedule(begin, stopRunnable)) begin.run();
    }

    @WrapOperation(method = "transitionState", at = @At(value = "INVOKE", target = "Ljava/lang/Runnable;run()V", ordinal = 0))
    private void auram$cancelOldWorld(Runnable stop, Operation<Void> run) {
        JeiStartWork.cancel();
        if (auram$startInvoked) run.call(stop);
        auram$startInvoked = false;
    }
}
