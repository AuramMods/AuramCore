package art.arcane.auram.mixin.nomadic;

import art.arcane.auram.compat.nomadictents.NomadicProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import nomadictents.item.TentItem;
import nomadictents.tileentity.TentDoorBlockEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TentItem.class)
abstract class PitchingMixin {
    @WrapMethod(method = "placeTent", remap = false)
    private void auram$pitched(ItemStack stack, Level level, BlockPos pos, Direction direction, Player owner,
                               Operation<Void> original) {
        int before = stack.getCount();
        original.call(stack, level, pos, direction, owner);
        if (stack.getCount() < before && level instanceof ServerLevel world && owner instanceof ServerPlayer player
                && NomadicProgress.eligible(player) && world.getBlockEntity(pos) instanceof TentDoorBlockEntity door)
            NomadicProgress.pitched(player, world, pos, door);
    }
}
