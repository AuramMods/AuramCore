package art.arcane.auram.mixin.adventuring;

import art.arcane.auram.compat.terramity.AdventuringAdaptations;
import art.arcane.auram.compat.terramity.AdventuringProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.mcreator.terramity.procedures.PerishStaffRightclickedProcedure", remap = false)
public abstract class PerishWearMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/LevelAccessor;setBlock(Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/block/state/BlockState;I)Z", remap = true))
    private static boolean auram$checkPerishConversion(LevelAccessor world, BlockPos pos, BlockState state, int flags,
                                                        Operation<Boolean> original,
                                                        @Share("converted") LocalBooleanRef converted) {
        boolean changed = original.call(world, pos, state, flags);
        converted.set(changed);
        return changed;
    }

    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/ItemStack;hurt(ILnet/minecraft/util/RandomSource;Lnet/minecraft/server/level/ServerPlayer;)Z",
            remap = true))
    private static boolean auram$waiveSuccessfulPerishWear(ItemStack stack, int wear, RandomSource nativeRandom,
                                                           ServerPlayer owner, Operation<Boolean> original,
                                                           @Local(argsOnly = true) Entity actor,
                                                           @Share("converted") LocalBooleanRef converted) {
        if (converted.get() && actor instanceof ServerPlayer player) {
            boolean saved = AdventuringAdaptations.savesCharge(player, AdventuringAdaptations.Perk.DECAY, wear, player.getRandom());
            AdventuringProgress.work(player, "perish/converted", 16, "perishing", 1, 14);
            if (saved) return false;
        }
        return original.call(stack, wear, nativeRandom, owner);
    }
}
