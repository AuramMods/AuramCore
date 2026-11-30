package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.util.arcane.volmlib.util.hotload.ConfigHotloadEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;

@Mixin(value = ConfigHotloadEngine.class, remap = false)
abstract class AdaptHotloadWritesMixin {
    // Writes still take Adapt's per-file lock. The disabled watcher has no snapshots to maintain.
    @Inject(method = "noteSelfWrite", at = @At("HEAD"), cancellable = true)
    private void auram$skipWatcherBookkeeping(File file, String content, CallbackInfo ci) {
        ci.cancel();
    }
}
