package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.ZeroDimension;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Pseudo
@Mixin(targets = "me.cortex.voxy.server.ServerLodGenerator", remap = false)
abstract class ZeroVoxyGenerationMixin {
    @WrapOperation(method = "collectAnchors", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/server/players/PlayerList;getPlayers()Ljava/util/List;"))
    private List<ServerPlayer> auram$skipZeroPlayerAnchors(PlayerList list, Operation<List<ServerPlayer>> getPlayers) {
        List<ServerPlayer> players = getPlayers.call(list);
        if (players.stream().noneMatch(player -> ZeroDimension.contains(player.level()))) return players;
        return players.stream().filter(player -> !ZeroDimension.contains(player.level())).toList();
    }

    @WrapOperation(method = "collectAnchors", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/server/MinecraftServer;getLevel(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/server/level/ServerLevel;"))
    private ServerLevel auram$skipZeroSpawnAnchors(MinecraftServer server, ResourceKey<Level> key,
                                                 Operation<ServerLevel> getLevel) {
        return ZeroDimension.KEY.equals(key) ? null : getLevel.call(server, key);
    }
}
