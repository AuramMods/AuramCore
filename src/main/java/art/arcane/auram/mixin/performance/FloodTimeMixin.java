package art.arcane.auram.mixin.performance;

import art.arcane.auram.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.auram.photon.compat.lpv.RasterLightVolume", remap = false)
abstract class FloodTimeMixin {
    @Unique private long auram$start;
    @Unique private boolean auram$query;
    @Inject(method = "propagate", at = @At("HEAD"))
    private void auram$begin(CallbackInfo ci) {
        auram$start = FrameActivity.start();
        auram$query = FrameActivity.beginGpu(FrameActivity.Lane.FLOOD_GPU);
    }
    @Inject(method = "propagate", at = @At("RETURN"))
    private void auram$end(CallbackInfo ci) {
        FrameActivity.endGpu(auram$query);
        FrameActivity.finish(FrameActivity.Lane.FLOOD, auram$start);
    }

}
