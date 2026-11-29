package art.arcane.auram.mixin.nomadic;

import art.arcane.auram.compat.nomadictents.NomadicAdaptations;
import art.arcane.auram.compat.nomadictents.NomadicProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import nomadictents.block.FrameBlock;
import nomadictents.block.TentBlock;
import nomadictents.item.MalletItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(MalletItem.class)
abstract class MalletMixin {
    @WrapMethod(method = "getEffectiveness", remap = false)
    private int auram$buildStages(ItemStack tool, Level level, BlockState state, BlockPos pos, Player actor,
                                  Operation<Integer> original) {
        return original.call(tool, level, state, pos, actor)
                + NomadicAdaptations.benefit(actor, NomadicAdaptations.Perk.PEGS);
    }

    @WrapMethod(method = "useOn")
    private InteractionResult auram$completedFrame(UseOnContext context, Operation<InteractionResult> original) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState before = level.getBlockState(pos);
        InteractionResult result = original.call(context);
        if (result.consumesAction() && before.getBlock() instanceof FrameBlock && level instanceof ServerLevel world
                && context.getPlayer() instanceof ServerPlayer player && NomadicProgress.eligible(player)
                && level.getBlockState(pos).getBlock() instanceof TentBlock) {
            NomadicProgress.finishedFrame(player, world, pos);
        }
        return result;
    }

    @WrapOperation(method = {"useOn", "useInstant"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V"))
    private void auram$saveWear(ItemStack mallet, int amount, LivingEntity actor, Consumer<LivingEntity> broken,
                                Operation<Void> original) {
        if (!(actor instanceof ServerPlayer player) || !NomadicProgress.eligible(player) || mallet.isEmpty()
                || !NomadicProgress.saveMalletWear(player)) original.call(mallet, amount, actor, broken);
    }
}
