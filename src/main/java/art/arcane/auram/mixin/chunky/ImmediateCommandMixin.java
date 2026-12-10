package art.arcane.auram.mixin.chunky;

import com.llamalad7.mixinextras.sugar.Local;
import org.popcraft.chunky.command.CancelCommand;
import org.popcraft.chunky.command.StartCommand;
import org.popcraft.chunky.command.TrimCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {StartCommand.class, CancelCommand.class, TrimCommand.class}, remap = false)
abstract class ImmediateCommandMixin {
    @Inject(method = "execute", cancellable = true, at = @At(value = "INVOKE",
            target = "Lorg/popcraft/chunky/Chunky;setPendingAction(Lorg/popcraft/chunky/platform/Sender;Ljava/lang/Runnable;)V"))
    private void auram$runConfirmedAction(CallbackInfo ci, @Local Runnable action) {
        action.run();
        ci.cancel();
    }
}
