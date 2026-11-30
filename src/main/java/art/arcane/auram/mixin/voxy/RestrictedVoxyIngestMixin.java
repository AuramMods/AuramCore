package art.arcane.auram.mixin.voxy;

import art.arcane.auram.map.DimensionMapPolicy;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "me.cortex.voxy.common.world.service.VoxelIngestService", remap = false)
abstract class RestrictedVoxyIngestMixin {
    @Inject(method = "enqueueIngest", at = @At("HEAD"), cancellable = true)
    private void auram$skipRestrictedChunk(@Coerce Object engine, LevelChunk chunk, CallbackInfoReturnable<Boolean> ci) {
        if (DimensionMapPolicy.blocked(chunk.getLevel())) ci.setReturnValue(false);
    }
}
