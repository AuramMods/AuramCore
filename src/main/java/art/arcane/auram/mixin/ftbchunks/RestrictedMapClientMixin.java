package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.DimensionMapPolicy;
import art.arcane.auram.map.client.FtbDimensionVisits;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FTBChunksClient.class, remap = false)
abstract class RestrictedMapClientMixin {
    @Unique private MapManager auram$visitMapManager;
    @Unique private ResourceKey<Level> auram$lastVisitedDimension;

    @Inject(method = "clientTick", at = @At("HEAD"))
    private void auram$recordDimensionVisit(Minecraft client, CallbackInfo ci) {
        if (client.level == null || client.player == null || client.player.level() != client.level) return;
        MapManager manager = MapManager.getInstance().orElse(null);
        if (manager == null) return;

        var dimension = client.level.dimension();
        if (manager == auram$visitMapManager && dimension.equals(auram$lastVisitedDimension)) return;
        auram$visitMapManager = manager;
        auram$lastVisitedDimension = dimension;
        if (!DimensionMapPolicy.blocked(dimension)) {
            FtbDimensionVisits.record(manager.getDimension(dimension).directory);
        }
    }

    @Inject(method = "loggedOut", at = @At("RETURN"))
    private void auram$clearVisitCache(CallbackInfo ci) {
        auram$visitMapManager = null;
        auram$lastVisitedDimension = null;
    }

    @Inject(method = "handlePacket(Lnet/minecraft/network/protocol/game/ClientboundLevelChunkWithLightPacket;)V",
            at = @At("HEAD"), cancellable = true)
    private void auram$skipChunkMapping(ClientboundLevelChunkWithLightPacket packet, CallbackInfo ci) {
        if (DimensionMapPolicy.blocked(Minecraft.getInstance().level)) ci.cancel();
    }

    @Inject(method = "rerender", at = @At("HEAD"), cancellable = true)
    private void auram$skipBlockMapping(BlockPos pos, CallbackInfo ci) {
        if (DimensionMapPolicy.blocked(Minecraft.getInstance().level)) ci.cancel();
    }
}
