package art.arcane.auram.smoke.mixin;

import art.arcane.auram.smoke.DistantHorizonsSmoke;
import art.arcane.auram.smoke.VoxyLandingSmoke;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.RelativeMovement;

import java.util.Set;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class DhDeliveryProbeMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"))
    private void auram$recordLanding(double x, double y, double z, float yaw, float pitch,
                                      Set<RelativeMovement> relative, CallbackInfo ci) {
        if (VoxyLandingSmoke.ENABLED) VoxyLandingSmoke.position(player, x, z);
    }

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",
            at = @At("RETURN"))
    private void auram$chunkSent(Packet<?> packet, PacketSendListener listener, CallbackInfo ci) {
        if (VoxyLandingSmoke.ENABLED && packet instanceof ClientboundLevelChunkWithLightPacket chunk
                && player.serverLevel().getServer().isSameThread()) {
            VoxyLandingSmoke.sent(player, chunk.getX(), chunk.getZ());
        }
        // ChunkSending bypasses ServerPlayer.trackChunk and sends from the player tick.
        if (DistantHorizonsSmoke.SERVER && packet instanceof ClientboundLevelChunkWithLightPacket chunk
                && player.serverLevel().getServer().isSameThread()) {
            DistantHorizonsSmoke.delivered(player, new ChunkPos(chunk.getX(), chunk.getZ()));
        }
    }
}
