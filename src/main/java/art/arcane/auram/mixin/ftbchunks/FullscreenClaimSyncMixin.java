package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.client.FullscreenChunkClaims;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.net.SendChunkPacket;
import dev.ftb.mods.ftbchunks.net.SendGeneralDataPacket;
import dev.ftb.mods.ftblibrary.snbt.SNBTCompoundTag;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.UUID;

@Mixin(value = FTBChunksClient.class, remap = false)
abstract class FullscreenClaimSyncMixin {
    @Inject(method = "handlePlayerLogin", at = @At("HEAD"))
    private void auram$resetClaimSync(UUID server, SNBTCompoundTag config, CallbackInfo ci) {
        FullscreenChunkClaims.resetServerData();
    }

    @Inject(method = "loggedOut", at = @At("HEAD"))
    private void auram$dropClaimSync(LocalPlayer player, CallbackInfo ci) {
        FullscreenChunkClaims.resetServerData();
    }

    @Inject(method = "updateGeneralData", at = @At("RETURN"))
    private void auram$syncLimits(SendGeneralDataPacket.GeneralChunkData data, CallbackInfo ci) {
        FullscreenChunkClaims.syncLimits();
    }

    @Inject(method = "updateChunksFromServer", at = @At("HEAD"))
    private void auram$syncClaims(ResourceKey<Level> dimension, UUID team,
                                  Collection<SendChunkPacket.SingleChunk> chunks, CallbackInfo ci) {
        // This handler runs on the client thread, ahead of FTB's asynchronous raster updates.
        FullscreenChunkClaims.syncClaims(dimension, team, chunks);
    }
}
