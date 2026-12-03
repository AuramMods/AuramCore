package art.arcane.auram.smoke.mixin;

import art.arcane.auram.smoke.WorldgenMailboxProbe;
import net.minecraft.util.thread.ProcessorMailbox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ProcessorMailbox.class)
public abstract class WorldgenMailboxProbeMixin {
    @Shadow public abstract String name();
    @Unique private long auramSmoke$drainStarted;

    @Inject(method = "run", at = @At("HEAD"))
    private void auramSmoke$drainStart(CallbackInfo ci) {
        if (WorldgenMailboxProbe.ENABLED && "worldgen".equals(name())) auramSmoke$drainStarted = System.nanoTime();
    }

    @Inject(method = "run", at = @At("RETURN"))
    private void auramSmoke$drainEnd(CallbackInfo ci) {
        if (auramSmoke$drainStarted != 0) {
            WorldgenMailboxProbe.drained(System.nanoTime() - auramSmoke$drainStarted);
            auramSmoke$drainStarted = 0;
        }
    }

    @Inject(method = "pollTask", at = @At("RETURN"))
    private void auramSmoke$task(CallbackInfoReturnable<Boolean> cir) {
        if (auramSmoke$drainStarted != 0 && cir.getReturnValueZ()) WorldgenMailboxProbe.task();
    }
}
