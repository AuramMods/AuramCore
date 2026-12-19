package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.internal.util.RegionWriteAbort;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.level.chunk.storage.RegionFile$ChunkBuffer")
abstract class RegionFileChunkBufferMixin {
    @Inject(method = "close", at = @At("HEAD"), cancellable = true, remap = false)
    private void auram$skipFailedCommit(CallbackInfo callback) {
        if (RegionWriteAbort.isDiscarding()) {
            callback.cancel();
        }
    }
}
