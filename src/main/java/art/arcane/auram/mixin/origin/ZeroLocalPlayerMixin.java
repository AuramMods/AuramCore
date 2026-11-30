package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class ZeroLocalPlayerMixin {
    @Shadow @Final public ClientPacketListener connection;
    @Unique private float auram$zeroYaw = Float.NaN;
    @Unique private float auram$zeroPitch = Float.NaN;

    @Inject(method = "aiStep", at = @At("HEAD"), cancellable = true)
    private void auram$holdCameraAtOrigin(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        if (!ZeroDimension.contains(player.level())) return;
        player.setDeltaMovement(Vec3.ZERO);
        ci.cancel();
    }

    @Inject(method = "sendPosition", at = @At("HEAD"), cancellable = true)
    private void auram$sendOnlyLookInZero(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        if (!ZeroDimension.contains(player.level())) {
            auram$zeroYaw = Float.NaN;
            auram$zeroPitch = Float.NaN;
            return;
        }
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        if (yaw != auram$zeroYaw || pitch != auram$zeroPitch) {
            connection.send(new ServerboundMovePlayerPacket.Rot(yaw, pitch, player.onGround()));
            auram$zeroYaw = yaw;
            auram$zeroPitch = pitch;
        }
        ci.cancel();
    }
}
