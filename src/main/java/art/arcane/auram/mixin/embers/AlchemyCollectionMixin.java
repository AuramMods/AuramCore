package art.arcane.auram.mixin.embers;

import art.arcane.auram.compat.embers.EmbersProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rekindled.embers.block.AlchemyTabletBlock;
import com.rekindled.embers.blockentity.AlchemyTabletBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AlchemyTabletBlock.class)
public class AlchemyCollectionMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE", remap = false,
            target = "Lcom/rekindled/embers/util/Misc;useItemOnInventory(Lnet/minecraftforge/items/IItemHandlerModifiable;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult auram$collectResult(IItemHandlerModifiable inventory, Level level, Player actor, InteractionHand hand,
                                                   Operation<InteractionResult> original, BlockState state, Level useLevel, BlockPos pos) {
        ItemStack output = ItemStack.EMPTY;
        if (actor instanceof ServerPlayer && level.getBlockEntity(pos) instanceof AlchemyTabletBlockEntity tablet
                && tablet.outputMode) {
            output = inventory.getStackInSlot(0).copy();
        }
        var result = original.call(inventory, level, actor, hand);
        if (!output.isEmpty() && result.consumesAction() && inventory.getStackInSlot(0).isEmpty()
                && actor instanceof ServerPlayer player) {
            EmbersProgress.collectedAlchemy(player, output);
        }
        return result;
    }
}
