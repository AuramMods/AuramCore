package art.arcane.auram.mixin.performance;

import art.arcane.auram.client.performance.FrameActivity;
import net.minecraft.client.renderer.texture.TextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureManager.class)
abstract class AtlasTimeMixin {
    @Unique private long auram$tickStart;

    @Inject(method = "tick", at = @At("HEAD"))
    private void auram$tickBegin(CallbackInfo ci) {
        auram$tickStart = FrameActivity.start();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void auram$tickEnd(CallbackInfo ci) {
        FrameActivity.finish(FrameActivity.Lane.ATLAS, auram$tickStart);
    }
}
