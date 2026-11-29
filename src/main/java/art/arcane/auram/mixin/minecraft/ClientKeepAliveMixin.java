package art.arcane.auram.mixin.minecraft;

import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.BooleanSupplier;

@Mixin(ClientPacketListener.class)
public abstract class ClientKeepAliveMixin {
    @ModifyArg(method = "handleKeepAlive", index = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;sendWhen(Lnet/minecraft/network/protocol/Packet;Ljava/util/function/BooleanSupplier;Ljava/time/Duration;)V"))
    private BooleanSupplier auram$replyWithoutWaitingForRendering(BooleanSupplier original) {
        return () -> true;
    }
}
