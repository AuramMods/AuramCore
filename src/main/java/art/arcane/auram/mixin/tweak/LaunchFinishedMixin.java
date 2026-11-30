package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.launch.ClientLoadingProgress;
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

    @Inject(method = "doWorldLoad", at = @At("HEAD"))
    private void auram$startIntegratedServer(CallbackInfo ci) {
        var attempt = ClientLoadingProgress.current();
        if (attempt != null) attempt.mark(ClientLoadingProgress.Phase.STARTING_INTEGRATED_SERVER);
    }

    @Inject(method = "doWorldLoad", at = @At(value = "INVOKE", target = "Ljava/lang/Thread;yield()V"))
    private void auram$refreshWhileAwaitingWorld(CallbackInfo ci) {
        ClientLoadingProgress.refreshWhileLoading();
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;render(FJZ)V"))
    private void auram$beforeRenderingAFrame(CallbackInfo ci) {
        ClientLoadingProgress.beforeFrame((Minecraft) (Object) this);
    }

    @Inject(method = "destroy", at = @At("HEAD"))
    private void auram$abandonIncompleteLaunch(CallbackInfo ci) {
        LaunchProgress.abort();
        ClientLoadingProgress.abort(ClientLoadingProgress.current());
    }
}
