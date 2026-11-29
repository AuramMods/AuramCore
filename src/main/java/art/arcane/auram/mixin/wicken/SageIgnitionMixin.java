package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenProgress;
import art.arcane.auram.compat.wicken.WickenWorkstation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.joefoxe.hexerei.block.custom.SageBurningPlate;
import net.joefoxe.hexerei.tileentity.SageBurningPlateTile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = SageBurningPlate.class, remap = false)
abstract class SageIgnitionMixin {
    @WrapMethod(method = "use", remap = true)
    private InteractionResult wicken$ignite(BlockState state, Level level, BlockPos pos, Player player,
                                             InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
        boolean attempted = player instanceof ServerPlayer && !state.getValue(SageBurningPlate.LIT)
                && player.getItemInHand(hand).is(Items.FLINT_AND_STEEL);
        InteractionResult result = original.call(state, level, pos, player, hand, hit);
        if (attempted && result.consumesAction() && level.getBlockEntity(pos) instanceof SageBurningPlateTile station
                && station.getBlockState().getValue(SageBurningPlate.LIT)) {
            WickenWorkstation.record(station, "sage", player, 0, 1);
            WickenProgress.work(player, "sage/ignite", 14, "sage", 1, 12);
        }
        return result;
    }
}
