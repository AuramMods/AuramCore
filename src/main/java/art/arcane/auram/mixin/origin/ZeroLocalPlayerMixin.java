package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class ZeroLocalPlayerMixin {
    @Inject(method = "aiStep", at = @At("HEAD"), cancellable = true)
    private void auram$holdCameraAtOrigin(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        if (!ZeroDimension.contains(player.level())) return;
        ZeroDimension.lockPose(player);
        player.setDeltaMovement(Vec3.ZERO);
        ci.cancel();
    }

    @Inject(method = "sendPosition", at = @At("HEAD"), cancellable = true)
    private void auram$suppressMovementInZero(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        if (ZeroDimension.contains(player.level())) ci.cancel();
    }
}
