package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPacketListener.class)
abstract class ZeroClientConnectionMixin {
    @Shadow private ClientLevel level;

    @Inject(method = {"sendChat", "sendCommand"}, at = @At("HEAD"), cancellable = true)
    private void auram$restrictChatInput(CallbackInfo ci) {
        if (ZeroDimension.contains(level)) ci.cancel();
    }

    @Inject(method = "sendUnsignedCommand", at = @At("HEAD"), cancellable = true)
    private void auram$restrictUnsignedCommands(CallbackInfoReturnable<Boolean> cir) {
        if (ZeroDimension.contains(level)) cir.setReturnValue(false);
    }

    @Inject(method = "send", at = @At("HEAD"), cancellable = true)
    private void auram$restrictZeroPackets(Packet<?> packet, CallbackInfo ci) {
        if (ZeroDimension.contains(level) && (packet instanceof ServerboundChatPacket
                || packet instanceof ServerboundChatCommandPacket
                || packet instanceof ServerboundMovePlayerPacket move && move.hasPosition())) ci.cancel();
    }
}
