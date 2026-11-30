package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.OriginApi;
import art.arcane.auram.origin.OriginStart;
import art.arcane.auram.origin.ZeroDimension;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

@Mixin(ServerPlayer.class)
abstract class ZeroServerPlayerMixin {
    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDFF)V", at = @At("HEAD"), cancellable = true)
    private void auram$restrictZeroEntry(ServerLevel destination, double x, double y, double z, float yaw, float pitch,
                                         CallbackInfo ci) {
        if (!OriginStart.permitTravel((ServerPlayer) (Object) this, destination.dimension())) ci.cancel();
    }

    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z",
            at = @At("HEAD"), cancellable = true)
    private void auram$restrictCommandTeleport(ServerLevel destination, double x, double y, double z,
                                               Set<RelativeMovement> relative, float yaw, float pitch,
                                               CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (!OriginStart.permitTravel(player, destination.dimension())) cir.setReturnValue(false);
    }

    @WrapOperation(method = "loadGameTypes", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/level/ServerPlayerGameMode;setGameModeForPlayer(Lnet/minecraft/world/level/GameType;Lnet/minecraft/world/level/GameType;)V"))
    private void auram$loadZeroSpectator(ServerPlayerGameMode gameMode, GameType current, GameType previous,
                                         Operation<Void> setGameMode) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        setGameMode.call(gameMode, ZeroDimension.contains(player.level()) ? GameType.SPECTATOR : current, previous);
    }

    @Inject(method = "broadcastToPlayer", at = @At("HEAD"), cancellable = true)
    private void auram$hideZeroPlayers(ServerPlayer viewer, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (viewer != player && ZeroDimension.contains(player.level())) cir.setReturnValue(false);
    }

    @Inject(method = "setServerLevel", at = @At("HEAD"))
    private void auram$recordForcedZeroTransfer(ServerLevel destination, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (player.connection != null && ZeroDimension.contains(destination) && OriginApi.currentOrigin(player).isPresent()) {
            OriginStart.rememberReturnPoint(player);
        }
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
