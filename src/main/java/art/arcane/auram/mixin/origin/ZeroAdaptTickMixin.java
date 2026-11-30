package art.arcane.auram.mixin.origin;

import art.arcane.adapt.engine.world.AdaptPlayer;
import art.arcane.adapt.platform.entity.PlayerRef;
import art.arcane.auram.compat.adapt.ZeroAdapt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AdaptPlayer.class, remap = false)
abstract class ZeroAdaptTickMixin {
    @Shadow public abstract PlayerRef getPlayer();

    @Inject(method = "onTick", at = @At("HEAD"), cancellable = true)
    private void auram$suspendAdaptPlayer(CallbackInfo ci) {
        if (ZeroAdapt.suspended(getPlayer())) ci.cancel();
    }
}
