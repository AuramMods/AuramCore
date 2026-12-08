package art.arcane.auram.mixin.performance;

import art.arcane.auram.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.gl.program.ComputeProgram", remap = false)
abstract class ComputeTimeMixin {
    @Unique private boolean auram$query;
    @Unique private long auram$start;
    @Inject(method = "dispatch", at = @At("HEAD"))
    private void auram$begin(CallbackInfo ci) {
        var lane = FrameActivity.currentLane();
        auram$start = lane == FrameActivity.Lane.FLOOD_GPU ? FrameActivity.start() : 0;
        auram$query = FrameActivity.beginGpu(lane);
    }
    @Inject(method = "dispatch", at = @At("RETURN"))
    private void auram$end(CallbackInfo ci) {
        FrameActivity.endGpu(auram$query);
        FrameActivity.finish(FrameActivity.Lane.FLOOD, auram$start);
    }
}
