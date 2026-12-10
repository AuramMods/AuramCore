package art.arcane.auram.mixin.weather;

import art.arcane.auram.client.performance.AmbientBlockScan;
import art.arcane.auram.client.performance.ClientTickBudget;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "org.orecruncher.dsurround.lib.scanner.CuboidScanner", remap = false)
abstract class AmbientMovementMixin {
    // Scanner.tick stops when nextPos returns null. Yield before advancing its cursor.
    @Inject(method = "nextPos", at = @At("HEAD"), cancellable = true)
    private void auram$yieldFullScan(CallbackInfoReturnable<BlockPos> ci) {
        if ((Object) this instanceof AmbientBlockScan.Owner && !ClientTickBudget.INSTANCE.timeLeft()) {
            ci.setReturnValue(null);
        }
    }

    @Inject(method = "updateScan", at = @At("HEAD"), cancellable = true)
    private void auram$move(@Coerce Object next, @Coerce Object previous, @Coerce Object intersection, CallbackInfo ci) {
        if ((Object) this instanceof AmbientBlockScan.Owner scanner) {
            scanner.auram$move(((AmbientBlockScan.BoundsView) previous).auram$bounds(),
                    ((AmbientBlockScan.BoundsView) next).auram$bounds());
            ci.cancel();
        }
    }
}
