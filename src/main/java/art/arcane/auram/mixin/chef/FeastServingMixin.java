package art.arcane.auram.mixin.chef;

import art.arcane.auram.compat.chef.ChefProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import vectorwing.farmersdelight.common.block.FeastBlock;

@Mixin(value = FeastBlock.class, remap = false)
abstract class FeastServingMixin {
    @WrapMethod(method = "takeServing")
    private InteractionResult auram$hostedPortion(LevelAccessor level, BlockPos pos, BlockState state, Player actor,
                                                 InteractionHand hand, Operation<InteractionResult> original) {
        var feast = (FeastBlock) (Object) this;
        var id = BuiltInRegistries.BLOCK.getKey(feast);
        int before = state.getValue(feast.getServingsProperty());
        var result = original.call(level, pos, state, actor, hand);
        if (!(actor instanceof ServerPlayer player) || !result.consumesAction() || before <= 0
                || !ChefProgress.MOD.equals(id.getNamespace())) return result;
        var after = level.getBlockState(pos);
        if (after.is(feast) ? after.getValue(feast.getServingsProperty()) < before : before == 1) {
            ChefProgress.work(player, "service/" + id.getPath(), 14, "feasts", 1, 16);
        }
        return result;
    }
}
