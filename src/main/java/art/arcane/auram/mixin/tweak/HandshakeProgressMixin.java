package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.launch.ClientLoadingProgress;
import art.arcane.auram.client.launch.ClientLoadingProgress.Phase;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientHandshakePacketListenerImpl.class)
abstract class HandshakeProgressMixin {
    @Unique private ClientLoadingProgress.Attempt auram$attempt;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void auram$connected(CallbackInfo ci) {
        auram$attempt = ClientLoadingProgress.current();
        if (auram$attempt != null) auram$attempt.mark(Phase.CONNECTED);
    }

    @Inject(method = "handleHello", at = @At("HEAD"))
    private void auram$encrypting(CallbackInfo ci) {
        if (auram$attempt != null) auram$attempt.mark(Phase.ENCRYPTING);
    }

    @Inject(method = "handleGameProfile", at = @At("HEAD"))
    private void auram$loginAccepted(CallbackInfo ci) {
        if (auram$attempt != null) auram$attempt.mark(Phase.LOGIN_ACCEPTED);
    }

    @Inject(method = "onDisconnect", at = @At("HEAD"))
    private void auram$failedLogin(CallbackInfo ci) {
        ClientLoadingProgress.abort(auram$attempt);
    }
}
