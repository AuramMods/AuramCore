package art.arcane.auram.mixin.performance;

import art.arcane.auram.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pathways.FullScreenQuadRenderer", remap = false)
abstract class QuadTimeMixin {
    @Unique private boolean auram$query;
    @Inject(method = "renderQuad", at = @At("HEAD"))
    private void auram$begin(CallbackInfo ci) { auram$query = FrameActivity.beginProgram(); }
    @Inject(method = "renderQuad", at = @At("RETURN"))
    private void auram$end(CallbackInfo ci) { FrameActivity.endGpu(auram$query); }
}
