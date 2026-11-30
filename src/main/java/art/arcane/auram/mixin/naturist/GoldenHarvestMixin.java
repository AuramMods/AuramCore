package art.arcane.auram.mixin.naturist;

import art.arcane.auram.compat.naturesaura.NaturistProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.ellpeck.naturesaura.blocks.BlockGoldenLeaves;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayerGameMode.class)
abstract class GoldenHarvestMixin {
    @WrapOperation(method = "destroyBlock", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/block/Block;playerDestroy(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/item/ItemStack;)V"))
    private void auram$harvested(Block block, Level level, Player player, BlockPos pos, BlockState state,
                                 BlockEntity entity, ItemStack tool, Operation<Void> original) {
        original.call(block, level, player, pos, state, entity, tool);
        if (block instanceof BlockGoldenLeaves && state.getValue(BlockGoldenLeaves.STAGE) == BlockGoldenLeaves.HIGHEST_STAGE)
            NaturistProgress.work(player, "gold/harvest", 10, "harvest", 1, 12);
    }
}
