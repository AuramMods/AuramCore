package art.arcane.auram.mixin.performance;

import art.arcane.auram.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.IrisRenderingPipeline", remap = false)
abstract class ShadowsTimeMixin {
    @Unique private long auram$renderShadowsStart;

    @Inject(method = "renderShadows", at = @At("HEAD"))
    private void auram$renderShadowsBegin(CallbackInfo ci) {
        auram$renderShadowsStart = FrameActivity.start();
    }

    @Inject(method = "renderShadows", at = @At("RETURN"))
    private void auram$renderShadowsEnd(CallbackInfo ci) {
        FrameActivity.finish(FrameActivity.Lane.SHADOW, auram$renderShadowsStart);
    }
}
