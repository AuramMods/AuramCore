package art.arcane.auram.mixin.occult;

import art.arcane.auram.compat.occultism.OccultProgress;
import com.klikli_dev.occultism.common.item.tool.ChalkItem;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(ChalkItem.class)
abstract class ChalkMixin {
    @WrapOperation(method = "useOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean auram$placedMark(Level level, BlockPos pos, BlockState next, Operation<Boolean> original,
                                    @Share("placed") LocalBooleanRef placed) {
        boolean result = original.call(level, pos, next);
        placed.set(result);
        return result;
    }

    @WrapOperation(method = "useOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V"))
    private void auram$chalkWear(ItemStack chalk, int wear, LivingEntity actor, Consumer<LivingEntity> broken,
                                 Operation<Void> original, @Share("placed") LocalBooleanRef placed) {
        if (!placed.get() || !(actor instanceof ServerPlayer player) || !OccultProgress.eligible(player)
                || !OccultProgress.mark(player)) original.call(chalk, wear, actor, broken);
    }
}
