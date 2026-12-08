package art.arcane.auram.mixin.performance;

import art.arcane.auram.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.VoxyRenderSystem", remap = false)
abstract class VoxyTimeMixin {
    @Unique private long auram$renderOpaqueStart;

    @Inject(method = "renderOpaque", at = @At("HEAD"))
    private void auram$renderOpaqueBegin(CallbackInfo ci) {
        auram$renderOpaqueStart = FrameActivity.start();
    }

    @Inject(method = "renderOpaque", at = @At("RETURN"))
    private void auram$renderOpaqueEnd(CallbackInfo ci) {
        FrameActivity.finish(FrameActivity.Lane.LOD, auram$renderOpaqueStart);
    }
}
