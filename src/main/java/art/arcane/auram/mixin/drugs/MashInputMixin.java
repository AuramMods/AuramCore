package art.arcane.auram.mixin.drugs;

import art.arcane.auram.compat.drugs.DrugsProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import ivorius.psychedelicraft.block.MashTubBlock;
import ivorius.psychedelicraft.block.entity.MashTubBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MashTubBlock.class)
abstract class MashInputMixin {
    @WrapOperation(method = "interact", remap = false, at = @At(value = "INVOKE",
            target = "Livorius/psychedelicraft/block/entity/MashTubBlockEntity;addIngredient(Lnet/minecraft/world/item/ItemStack;)Z", remap = false))
    private static boolean auram$mashOperator(MashTubBlockEntity machine, ItemStack held, Operation<Boolean> original,
                                              Level level, BlockPos pos, Player actor, InteractionHand hand) {
        boolean accepted = original.call(machine, held);
        if (accepted && machine.isStewing()) DrugsProgress.operator(machine, actor);
        return accepted;
    }
}
