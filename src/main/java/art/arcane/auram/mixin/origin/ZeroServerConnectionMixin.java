package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ZeroServerConnectionMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handleMovePlayer", at = @At("HEAD"), cancellable = true)
    private void auram$rejectZeroMovement(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        if (ZeroDimension.contains(player.level()) && packet.hasPosition()) ci.cancel();
    }

    @Inject(method = {"handleChat", "handleChatCommand"}, at = @At("HEAD"), cancellable = true)
    private void auram$rejectZeroChat(CallbackInfo ci) {
        if (ZeroDimension.contains(player.level())) ci.cancel();
    }
}
