package art.arcane.auram.mixin.drugs;

import art.arcane.auram.compat.drugs.DrugsProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import ivorius.psychedelicraft.block.AgavePlantBlock;
import ivorius.psychedelicraft.block.LatticeCropBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;

@Mixin({AgavePlantBlock.class, LatticeCropBlock.class})
abstract class CropShearingMixin {
    @WrapMethod(method = "use")
    private InteractionResult auram$harvest(BlockState previous, Level level, BlockPos pos, Player actor,
                                            InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
        InteractionResult result = original.call(previous, level, pos, actor, hand, hit);
        if (!result.consumesAction() || !(actor instanceof ServerPlayer player) || !DrugsProgress.eligible(player)) return result;
        BlockState current = level.getBlockState(pos);
        if (!current.is(previous.getBlock())) return result;
        if (previous.getBlock() instanceof AgavePlantBlock
                && current.getValue(AgavePlantBlock.AGE) < previous.getValue(AgavePlantBlock.AGE)) {
            DrugsProgress.shear(player);
        } else if (previous.getBlock() instanceof LatticeCropBlock
                && current.getValue(LatticeCropBlock.AGE) < previous.getValue(LatticeCropBlock.AGE)) {
            String crop = BuiltInRegistries.BLOCK.getKey(previous.getBlock()).getPath();
            DrugsProgress.work(player, "harvest/" + crop, 7, "harvest", 1, 12);
        }
        return result;
    }
}
