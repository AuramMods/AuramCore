package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.DimensionMapPolicy;
import dev.ftb.mods.ftbchunks.api.ClaimResult;
import dev.ftb.mods.ftbchunks.data.ChunkTeamDataImpl;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ChunkTeamDataImpl.class, remap = false)
abstract class RestrictedClaimMixin {
    @Inject(method = {"claim", "forceLoad"}, at = @At("HEAD"), cancellable = true)
    private void auram$denyRestrictedDimension(CommandSourceStack source, ChunkDimPos pos, boolean simulate,
                                               CallbackInfoReturnable<ClaimResult> ci) {
        if (DimensionMapPolicy.blocked(pos.dimension())) {
            ci.setReturnValue(ClaimResult.StandardProblem.DIMENSION_FORBIDDEN);
        }
    }
}
