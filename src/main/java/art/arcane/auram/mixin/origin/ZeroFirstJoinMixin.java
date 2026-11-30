package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.OriginHome;
import art.arcane.auram.origin.OriginStart;
import art.arcane.auram.origin.ZeroDimension;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerList.class)
abstract class ZeroFirstJoinMixin {
    @Inject(method = "respawn", at = @At("HEAD"))
    private void auram$prepareDeathRespawn(ServerPlayer player, boolean keepEverything, CallbackInfoReturnable<ServerPlayer> cir) {
        if (!keepEverything) OriginHome.prepareDeathRespawn(player);
    }

    @ModifyVariable(method = "respawn", at = @At(value = "LOAD", ordinal = 0), ordinal = 0)
    private ServerLevel auram$deathSpawnWorld(ServerLevel spawnWorld, ServerPlayer player, boolean keepEverything) {
        // Initial Dimension rewrites the saved spawn world when this local is stored.
        return auram$originDeathWorld(spawnWorld, player, keepEverything);
    }

    @ModifyVariable(method = "respawn", at = @At(value = "STORE", ordinal = 0), ordinal = 1)
    private ServerLevel auram$deathDestinationWorld(ServerLevel destination, ServerPlayer player, boolean keepEverything) {
        return auram$originDeathWorld(destination, player, keepEverything);
    }

    @Unique
    private static ServerLevel auram$originDeathWorld(ServerLevel vanilla, ServerPlayer player, boolean keepEverything) {
        var home = keepEverything ? null : OriginHome.deathFallbackLevel(player);
        return home == null ? vanilla : home;
    }

    @WrapOperation(method = "placeNewPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;load(Lnet/minecraft/server/level/ServerPlayer;)Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag auram$rememberFirstJoin(PlayerList list, ServerPlayer player, Operation<CompoundTag> load) {
        CompoundTag saved = load.call(list, player);
        OriginStart.prepareLogin(player, saved);
        return saved;
    }

    @WrapOperation(method = "placeNewPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;getLevel(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/server/level/ServerLevel;"))
    private ServerLevel auram$chooseFirstJoinDimension(MinecraftServer server, ResourceKey<Level> dimension,
                                                       Operation<ServerLevel> getLevel,
                                                       @Local(argsOnly = true) ServerPlayer player,
                                                       @Local(argsOnly = true) Connection connection) {
        return getLevel.call(server, OriginStart.loginDestination(player, connection, dimension));
    }

    @Inject(method = "placeNewPlayer", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/server/level/ServerPlayer;setServerLevel(Lnet/minecraft/server/level/ServerLevel;)V"))
    private void auram$startAtOrigin(Connection connection, ServerPlayer player, CallbackInfo ci) {
        if (ZeroDimension.contains(player.level())) {
            ZeroDimension.lockPose(player);
        }
    }
}
