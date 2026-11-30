package art.arcane.auram.mixin.druid;

import art.arcane.auram.compat.rootsclassic.DruidProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import elucent.rootsclassic.item.MutatingPowderItem;
import elucent.rootsclassic.mutation.MutagenRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MutatingPowderItem.class)
abstract class MutationMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE", remap = false,
            target = "Lelucent/rootsclassic/mutation/MutagenRecipe;onCrafted(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)V"))
    private void auram$mutated(MutagenRecipe recipe, Level level, BlockPos pos, Player player, Operation<Void> original) {
        original.call(recipe, level, pos, player);
        if (level.getBlockState(pos) == recipe.result) DruidProgress.mutation(player, recipe.result);
    }
}
