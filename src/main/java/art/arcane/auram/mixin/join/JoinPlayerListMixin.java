package art.arcane.auram.mixin.join;

import art.arcane.auram.join.JoinSnapshotNetwork;
import art.arcane.auram.join.RecipeReloadNetwork;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
abstract class JoinPlayerListMixin {
    @Shadow @Final private MinecraftServer server;

    @ModifyArg(method = "placeNewPlayer", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private Packet<?> auram$reuseSharedJoinData(Packet<?> packet, @Local(argsOnly = true) Connection connection) {
        return JoinSnapshotNetwork.shrink(server, connection, packet);
    }

    // Forge reloads tags first. Signal the same play connection before either update to
    // keep JEI from reading caches that mod recipe serializers are still populating.
    @Inject(method = "reloadResources", at = @At("HEAD"))
    private void auram$beginRecipeReload(CallbackInfo ci) {
        PlayerList list = (PlayerList) (Object) this;
        for (ServerPlayer player : list.getPlayers()) RecipeReloadNetwork.begin(player.connection.connection);
    }

    @Inject(method = "placeNewPlayer", at = @At("RETURN"))
    private void auram$releaseSnapshotAgreement(Connection connection, ServerPlayer player, CallbackInfo ci) {
        JoinSnapshotNetwork.finishJoin(connection);
    }
}
