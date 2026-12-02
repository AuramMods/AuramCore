package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.DimensionMapPolicy;
import art.arcane.auram.map.client.FullscreenChunkClaims;
import dev.ftb.mods.ftbchunks.FTBChunksWorldConfig;
import dev.ftb.mods.ftbchunks.api.ClaimResult;
import dev.ftb.mods.ftbchunks.client.gui.ChunkScreen;
import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.EnumMap;

@Mixin(value = ChunkScreen.class, remap = false)
abstract class FullscreenClaimScreenMixin {
    @Inject(method = "openChunkScreen", at = @At("HEAD"), cancellable = true)
    private static void auram$openClaimsOnFullscreenMap(CallbackInfo ci) {
        ci.cancel();
        var client = Minecraft.getInstance();
        if (client.player == null || DimensionMapPolicy.blocked(client.level)
                || !FTBChunksWorldConfig.playerHasMapStage(client.player)) return;
        var map = FullscreenChunkClaims.onScreen(client.screen);
        if (map == null) {
            LargeMapScreen.openMap();
            map = FullscreenChunkClaims.onScreen(client.screen);
        }
        if (map != null) map.auram$toggleChunkClaims();
    }

    @Inject(method = "notifyChunkUpdates", at = @At("HEAD"))
    private static void auram$showClaimResponse(int total, int changed,
                                               EnumMap<ClaimResult.StandardProblem, Integer> problems, CallbackInfo ci) {
        var map = FullscreenChunkClaims.onScreen(Minecraft.getInstance().screen);
        if (map != null) map.auram$chunkClaims().showResult(total, changed, problems.keySet());
    }
}
