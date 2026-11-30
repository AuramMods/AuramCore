package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.launch.ClientLoadingProgress;
import net.minecraft.realms.RealmsConnect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RealmsConnect.class)
abstract class RealmsConnectProgressMixin {
    @Unique private ClientLoadingProgress.Attempt auram$attempt;

    @Inject(method = "connect", at = @At("HEAD"))
    private void auram$startJoin(CallbackInfo ci) {
        auram$attempt = ClientLoadingProgress.serverJoin();
    }

    @Inject(method = "abort", at = @At("HEAD"))
    private void auram$cancelJoin(CallbackInfo ci) {
        ClientLoadingProgress.abort(auram$attempt);
    }
}
