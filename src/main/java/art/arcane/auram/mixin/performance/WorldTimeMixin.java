package art.arcane.auram.mixin.performance;

import art.arcane.auram.client.performance.FrameActivity;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class WorldTimeMixin {
    @Unique private long auram$renderLevelStart;

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void auram$renderLevelBegin(CallbackInfo ci) {
        auram$renderLevelStart = FrameActivity.start();
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void auram$renderLevelEnd(CallbackInfo ci) {
        FrameActivity.finish(FrameActivity.Lane.WORLD, auram$renderLevelStart);
    }
}
