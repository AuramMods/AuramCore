package art.arcane.auram.mixin.drugs;

import art.arcane.auram.compat.drugs.DrugsProgress;
import ivorius.psychedelicraft.block.RiftJarBlock;
import ivorius.psychedelicraft.block.entity.RiftJarBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RiftJarBlock.class)
abstract class RiftJarBlockMixin {
    @Inject(method = "use", at = @At("RETURN"))
    private void auram$operated(BlockState state, Level level, BlockPos pos, Player actor, InteractionHand hand,
                                BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        if (cir.getReturnValue().consumesAction() && level.getBlockEntity(pos) instanceof RiftJarBlockEntity jar)
            DrugsProgress.operator(jar, jar.isOpening() && jar.isSucking() ? actor : null);
    }
}
