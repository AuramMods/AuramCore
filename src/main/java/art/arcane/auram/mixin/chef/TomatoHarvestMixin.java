package art.arcane.auram.mixin.chef;

import art.arcane.auram.compat.chef.ChefProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import vectorwing.farmersdelight.common.block.TomatoVineBlock;

@Mixin(value = TomatoVineBlock.class, remap = false)
abstract class TomatoHarvestMixin {
    @WrapMethod(method = {"use", "m_6227_"})
    private InteractionResult auram$pickedFruit(BlockState state, Level level, BlockPos pos, Player actor,
                                               InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
        var result = original.call(state, level, pos, actor, hand, hit);
        if (!(actor instanceof ServerPlayer player) || !result.consumesAction()
                || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) return result;
        var crop = (TomatoVineBlock) (Object) this;
        var after = level.getBlockState(pos);
        if (crop.isMaxAge(state) && after.is(crop) && crop.getAge(after) == 0) {
            var tomato = ChefProgress.produce(state);
            if (!tomato.isEmpty() && ChefProgress.harvest(player, tomato)) Block.popResource(level, pos, tomato);
            if (state.getValue(TomatoVineBlock.ROPELOGGED)) {
                ChefProgress.work(player, "farm/trellis", 10, "harvest", 0, 0);
            }
        }
        return result;
    }
}
