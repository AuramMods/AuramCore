package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.OriginStart;
import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class ZeroServerPlayerMixin {
    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDFF)V", at = @At("HEAD"), cancellable = true)
    private void auram$restrictZeroEntry(ServerLevel destination, double x, double y, double z, float yaw, float pitch,
                                         CallbackInfo ci) {
        if (!OriginStart.permitTravel((ServerPlayer) (Object) this, destination.dimension())) ci.cancel();
    }

    @Inject(method = "broadcastToPlayer", at = @At("HEAD"), cancellable = true)
    private void auram$hideZeroPlayers(ServerPlayer viewer, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (viewer != player && ZeroDimension.contains(player.level())) cir.setReturnValue(false);
    }

    @Inject(method = "setServerLevel", at = @At("HEAD"))
    private void auram$recordForcedZeroTransfer(ServerLevel destination, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (player.connection != null && ZeroDimension.contains(destination)) OriginStart.rememberReturnPoint(player);
    }

    @Inject(method = "setGameMode", at = @At("HEAD"), cancellable = true)
    private void auram$enforceZeroSpectator(GameType mode, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (mode != GameType.SPECTATOR && ZeroDimension.contains(player.level())) cir.setReturnValue(false);
    }

    @Inject(method = "setCamera", at = @At("HEAD"), cancellable = true)
    private void auram$preventSpectatingAnotherEntity(Entity target, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (target != null && target != player && ZeroDimension.contains(player.level())) ci.cancel();
    }
}
