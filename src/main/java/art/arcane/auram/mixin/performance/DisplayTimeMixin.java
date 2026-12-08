package art.arcane.auram.mixin.performance;

import art.arcane.auram.client.performance.FrameActivity;
import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
abstract class DisplayTimeMixin {
    @Unique private long auram$updateDisplayStart;

    @Inject(method = "updateDisplay", at = @At("HEAD"))
    private void auram$updateDisplayBegin(CallbackInfo ci) {
        auram$updateDisplayStart = FrameActivity.start();
    }

    @Inject(method = "updateDisplay", at = @At("RETURN"))
    private void auram$updateDisplayEnd(CallbackInfo ci) {
        FrameActivity.finish(FrameActivity.Lane.PRESENT, auram$updateDisplayStart);
    }
}
