package art.arcane.auram.mixin.trinkster;

import art.arcane.auram.compat.trinkster.TrinksterAdaptations;
import art.arcane.auram.compat.trinkster.TrinksterProgress;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.mcjty.fancytrinkets.modules.effects.imp.GrowTickEffect;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GrowTickEffect.class, remap = false)
abstract class GrowthCharmMixin {
    @ModifyExpressionValue(method = "lambda$tick$3", at = @At(value = "FIELD",
            target = "Lcom/mcjty/fancytrinkets/modules/effects/imp/GrowTickEffect;blocks:I"))
    private int auram$samples(int count, @Local(argsOnly = true) ServerPlayer player,
                              @Share("sampleCap") LocalIntRef sampleCap) {
        if (count <= 0) return count;
        int cap = sampleCap.get();
        if (cap == 0) {
            int additional = TrinksterAdaptations.benefit(player, TrinksterAdaptations.Perk.GROW);
            cap = additional > 0 && TrinksterProgress.equipped(player, "grow_charm")
                    ? count + Math.min(additional, Integer.MAX_VALUE - count) : count;
            sampleCap.set(cap);
        }
        return cap;
    }

    @WrapOperation(method = "lambda$tick$3", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;randomTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;m_222972_(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V")
    })
    private void auram$observedGrowth(BlockState before, ServerLevel level, BlockPos pos, RandomSource random,
                                     Operation<Void> original, @Local(argsOnly = true) ServerPlayer player) {
        original.call(before, level, pos, random);
        if (!(before.getBlock() instanceof CropBlock crop)) return;
        var after = level.getBlockState(pos);
        if (after.is(crop) && crop.getAge(after) > crop.getAge(before) && TrinksterProgress.equipped(player, "grow_charm")) {
            TrinksterProgress.work(player, "effects/growth", 14, "growth", 1, 16);
        }
    }
}
