package art.arcane.auram.mixin.imperium;

import art.arcane.auram.origin.AristocratProgress;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "art.arcane.imperium.edit.RohPlacementJob", remap = false)
abstract class AristocratEditMixin {
    @Inject(method = "recordApplied", at = @At("TAIL"))
    private void auram$countCommittedEdit(@Coerce Object change, BlockState previous, ServerPlayer player,
                                         CallbackInfo callback) {
        if (!AristocratProgress.eligible(player)) return;
        var target = ((AristocratBlockChangeAccess) change).auram$state();
        if (previous.is(target.getBlock())) return;
        AristocratProgress.rohEdit(player, !target.isAir(), !previous.isAir());
        if (AristocratProgress.maturePeyote(previous)) {
            AristocratProgress.prove(player, "PeyoteHarvested");
        }
        if (AristocratProgress.isPeyote(target)) {
            AristocratProgress.prove(player, "PeyotePlanted");
        }
    }
}
