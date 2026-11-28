package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.ThaumcraftAdaptations;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BlockEntityInfusionMatrix.class, remap = false)
abstract class AdaptInfusionStabilityMixin {
    @Shadow private float stability;

    @Inject(method = "tryStartCraft", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.PUTFIELD,
            target = "Lcom/leclowndu93150/thaumaturge/content/infusion/BlockEntityInfusionMatrix;job:Lcom/leclowndu93150/thaumaturge/content/infusion/InfusionCraftJob;"))
    private void auram$steadyHand(ServerLevel level, Player player, CallbackInfoReturnable<Boolean> callback) {
        if (!(player instanceof ServerPlayer initiator)) return;
        int rank = ThaumcraftAdaptations.rank(initiator, ThaumcraftAdaptations.Ability.STEADY_HAND);
        if (rank > 0 && stability < BlockEntityInfusionMatrix.STABILITY_CAP) {
            stability = Math.min(BlockEntityInfusionMatrix.STABILITY_CAP, stability + 0.25F + 0.5F * rank);
        }
    }
}
