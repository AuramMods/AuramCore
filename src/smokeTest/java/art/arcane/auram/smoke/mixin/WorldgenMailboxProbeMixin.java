package art.arcane.auram.smoke.mixin;

import art.arcane.auram.smoke.WorldgenMailboxProbe;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.thread.ProcessorMailbox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ProcessorMailbox.class)
public abstract class WorldgenMailboxProbeMixin {
    @WrapOperation(method = "pollTask", at = @At(value = "INVOKE", target = "Ljava/lang/Runnable;run()V"))
    private void auramSmoke$timeWorldgenTask(Runnable task, Operation<Void> original) {
        if (!WorldgenMailboxProbe.ENABLED || !WorldgenMailboxProbe.observes(this)) {
            original.call(task);
            return;
        }
        WorldgenMailboxProbe.startTask();
        try {
            original.call(task);
        } finally {
            WorldgenMailboxProbe.finishTask();
        }
    }
}
