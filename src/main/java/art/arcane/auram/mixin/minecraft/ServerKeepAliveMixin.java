package art.arcane.auram.mixin.minecraft;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.Util;
import net.minecraft.network.protocol.game.ServerboundKeepAlivePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerKeepAliveMixin {
    @Unique private static final long AURAM_KEEP_ALIVE_INTERVAL_MS = 15_000L;
    @Unique private static final long AURAM_KEEP_ALIVE_DEADLINE_MS = 60_000L;

    @Shadow @Final private static Logger LOGGER;
    @Shadow public ServerPlayer player;
    @Shadow private long keepAliveTime;
    @Shadow private boolean keepAlivePending;

    // Packet Fixer substitutes its login timeout for the constant on the right of this comparison.
    @Definition(id = "keepAliveTime", field = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;keepAliveTime:J")
    @Expression("(? - this.keepAliveTime) >= ?")
    @WrapOperation(method = "tick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean auram$separateKeepAliveIntervals(long elapsed, long originalInterval, Operation<Boolean> compare) {
        long interval = keepAlivePending ? AURAM_KEEP_ALIVE_DEADLINE_MS : AURAM_KEEP_ALIVE_INTERVAL_MS;
        return compare.call(elapsed, interval);
    }

    @Inject(method = "tick",
            slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=keepAlive")),
            at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;disconnect(Lnet/minecraft/network/chat/Component;)V"))
    private void auram$logMissedKeepAlive(CallbackInfo ci) {
        LOGGER.warn("No gameplay keep-alive reply from {} for {} ms",
                player.getGameProfile().getName(), Util.getMillis() - keepAliveTime);
    }

    @Inject(method = "handleKeepAlive", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;disconnect(Lnet/minecraft/network/chat/Component;)V"))
    private void auram$logUnexpectedKeepAlive(ServerboundKeepAlivePacket packet, CallbackInfo ci) {
        LOGGER.warn("Unexpected gameplay keep-alive reply from {} (awaiting reply={})",
                player.getGameProfile().getName(), keepAlivePending);
    }
}
