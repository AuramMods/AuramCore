package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.DimensionMapPolicy;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FTBChunksClient.class, remap = false)
abstract class RestrictedMapClientMixin {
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
