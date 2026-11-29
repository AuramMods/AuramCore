package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.arcane.ArcaneAdaptations;
import art.arcane.auram.compat.arcane.ArcaneProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stal111.forbidden_arcanus.common.item.SoulExtractorItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(value = SoulExtractorItem.class, remap = false)
abstract class SoulSandWorkMixin {
    @WrapOperation(method = "finishUsingItem", remap = true, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V"))
    private void arcane$wear(ItemStack stack, int wear, LivingEntity user, Consumer<LivingEntity> onBreak,
                              Operation<Void> original) {
        int preserve = user instanceof net.minecraft.world.entity.player.Player player
                ? ArcaneAdaptations.benefit(player, ArcaneAdaptations.Perk.SOUL) : 0;
        if (preserve <= 0 || user.getRandom().nextInt(100) >= preserve) original.call(stack, wear, user, onBreak);
    }

    @WrapOperation(method = "finishUsingItem", remap = true, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean arcane$paidSand(Level level, BlockPos pos, BlockState state, Operation<Boolean> original,
                                       ItemStack stack, Level useLevel, LivingEntity user) {
        boolean changed = original.call(level, pos, state);
        if (changed && user instanceof net.minecraft.world.entity.player.Player player) {
            ArcaneProgress.work(player, "soul/sand", 11, "souls", 1, 20);
        }
        return changed;
    }
}
