package art.arcane.auram.mixin.performance;

import art.arcane.auram.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.render.chunk.RenderSectionManager", remap = false)
abstract class TerrainTimeMixin {
    @Unique private long auram$uploadChunksStart;

    @Inject(method = "uploadChunks", at = @At("HEAD"))
    private void auram$uploadChunksBegin(CallbackInfo ci) {
        auram$uploadChunksStart = FrameActivity.start();
    }

    @Inject(method = "uploadChunks", at = @At("RETURN"))
    private void auram$uploadChunksEnd(CallbackInfo ci) {
        FrameActivity.finish(FrameActivity.Lane.UPLOAD, auram$uploadChunksStart);
    }

    @Unique private long auram$renderLayerStart;

    @Inject(method = "renderLayer", at = @At("HEAD"))
    private void auram$renderLayerBegin(CallbackInfo ci) {
        auram$renderLayerStart = FrameActivity.start();
    }

    @Inject(method = "renderLayer", at = @At("RETURN"))
    private void auram$renderLayerEnd(CallbackInfo ci) {
        FrameActivity.finish(FrameActivity.Lane.TERRAIN, auram$renderLayerStart);
    }
}
