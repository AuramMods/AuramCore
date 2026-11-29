package art.arcane.auram.mixin.fishing;

import art.arcane.auram.compat.aquaculture.FishingAdaptations;
import art.arcane.auram.compat.aquaculture.FishingProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teammetallurgy.aquaculture.block.WormFarmBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WormFarmBlock.class)
abstract class WormFarmMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$manualHarvest(Level world, Entity entity, Operation<Boolean> original, BlockState state,
                                        Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (entity instanceof ItemEntity drop && FishingProgress.is(drop.getItem(), "worm")
                && FishingAdaptations.savesCharge(player, FishingAdaptations.Perk.WORM, 1, level.random))
            drop.setItem(drop.getItem().copyWithCount(2));
        boolean accepted = original.call(world, entity);
        if (accepted) FishingProgress.work(player, "bait/harvest", 10, "bait", 2, 20);
        return accepted;
    }
}
