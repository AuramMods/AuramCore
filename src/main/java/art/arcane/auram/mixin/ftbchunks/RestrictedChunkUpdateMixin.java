package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.DimensionMapPolicy;
import dev.ftb.mods.ftbchunks.client.map.ChunkUpdateTask;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ChunkUpdateTask.class, remap = false)
abstract class RestrictedChunkUpdateMixin {
    @Shadow @Final private Level level;

    @Inject(method = "runMapTask", at = @At("HEAD"), cancellable = true)
    private void auram$skipQueuedMapping(CallbackInfo ci) {
        if (DimensionMapPolicy.blocked(level)) ci.cancel();
    }
}
