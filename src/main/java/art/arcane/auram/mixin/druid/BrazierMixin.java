package art.arcane.auram.mixin.druid;

import art.arcane.auram.compat.rootsclassic.DruidAdaptations;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import elucent.rootsclassic.block.brazier.BrazierBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BrazierBlockEntity.class, remap = false)
abstract class BrazierMixin {
    @Shadow private int progress;

    @WrapOperation(method = "activate", at = @At(value = "INVOKE",
            target = "Lelucent/rootsclassic/block/brazier/BrazierBlockEntity;startBurning()V"))
    private void auram$burnDuration(BrazierBlockEntity brazier, Operation<Void> original, Level level,
                                    BlockPos pos, BlockState state, Player operator) {
        boolean newFire = !brazier.isBurning();
        original.call(brazier);
        if (newFire) progress += DruidAdaptations.benefit(operator, DruidAdaptations.Perk.INCENSE);
    }
}
