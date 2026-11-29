package art.arcane.auram.mixin.minecraft;

import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.timeout.ReadTimeoutException;
import io.netty.handler.timeout.ReadTimeoutHandler;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.PacketFlow;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
public abstract class ReadTimeoutTraceMixin {
    @Shadow @Final private static Logger LOGGER;
    @Shadow private PacketListener packetListener;
    @Shadow public abstract PacketFlow getReceiving();

    @Inject(method = "exceptionCaught", at = @At("HEAD"))
    private void auram$logSocketReadTimeout(ChannelHandlerContext context, Throwable cause, CallbackInfo ci) {
        if (cause instanceof ReadTimeoutException) {
            ReadTimeoutHandler timeout = context.pipeline().get(ReadTimeoutHandler.class);
            String listener = packetListener == null ? "none" : packetListener.getClass().getSimpleName();
            LOGGER.warn("Socket read timeout receiving {} (listener={}, configured idle={} ms)",
                    getReceiving(), listener, timeout == null ? "unknown" : timeout.getReaderIdleTimeInMillis());
        }
    }
}
