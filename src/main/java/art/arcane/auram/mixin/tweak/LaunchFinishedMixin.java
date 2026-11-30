package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.launch.LaunchProgress;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class LaunchFinishedMixin {
    @Inject(method = "setInitialScreen", at = @At("RETURN"))
    private void auram$finishLaunch(CallbackInfo ci) {
        LaunchProgress.finish();
    }

    @Inject(method = "destroy", at = @At("HEAD"))
    private void auram$abandonIncompleteLaunch(CallbackInfo ci) {
        LaunchProgress.abort();
    }
}
