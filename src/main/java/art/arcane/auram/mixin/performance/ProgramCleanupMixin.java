package art.arcane.auram.mixin.performance;

import art.arcane.auram.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = {"net.irisshaders.iris.gl.program.Program", "net.irisshaders.iris.gl.program.ComputeProgram"}, remap = false)
abstract class ProgramCleanupMixin {
    @Shadow(remap = false) public abstract int getProgramId();

    @Inject(method = "destroyInternal", at = @At("HEAD"))
    private void auram$forget(CallbackInfo ci) {
        FrameActivity.forget(getProgramId());
    }
}
