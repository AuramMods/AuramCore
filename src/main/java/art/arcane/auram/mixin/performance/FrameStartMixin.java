package art.arcane.auram.mixin.performance;

import art.arcane.auram.client.performance.FrameActivity;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class FrameStartMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void auram$frame(CallbackInfo ci) { FrameActivity.frameStart(); }
}
