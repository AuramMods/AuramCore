package art.arcane.auram.mixin.fishing;

import art.arcane.auram.compat.aquaculture.FishingProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayerGameMode.class)
abstract class DiveHarvestMixin {
    @WrapOperation(method = "destroyBlock", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/block/Block;playerDestroy(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/item/ItemStack;)V"))
    private void auram$underwater(Block block, Level level, Player player, BlockPos pos, BlockState state,
                                  BlockEntity entity, ItemStack tool, Operation<Void> original) {
        original.call(block, level, player, pos, state, entity, tool);
        if (player.isEyeInFluid(FluidTags.WATER)
                && (FishingProgress.is(tool, "neptunium_pickaxe") || FishingProgress.is(tool, "neptunium_shovel")))
            FishingProgress.work(player, "deepwater/mined", 12, "deep_mining", 1, 15);
    }
}
