package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.launch.ClientLoadingProgress;
import net.minecraft.client.gui.screens.ConnectScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ConnectScreen.class)
abstract class ConnectProgressMixin {
    @Unique private ClientLoadingProgress.Attempt auram$attempt;

    @Inject(method = "connect", at = @At("HEAD"))
    private void auram$startJoin(CallbackInfo ci) {
        auram$attempt = ClientLoadingProgress.serverJoin();
    }

    @Inject(method = "lambda$init$0(Lnet/minecraft/client/gui/components/Button;)V", at = @At("HEAD"))
    private void auram$cancelJoin(CallbackInfo ci) {
        ClientLoadingProgress.abort(auram$attempt);
    }
}
