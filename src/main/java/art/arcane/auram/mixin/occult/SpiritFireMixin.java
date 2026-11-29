package art.arcane.auram.mixin.occult;

import art.arcane.auram.compat.occultism.OccultProgress;
import com.klikli_dev.occultism.common.block.SpiritFireBlock;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SpiritFireBlock.class)
abstract class SpiritFireMixin {
    @WrapOperation(method = "entityInside", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/Containers;dropItemStack(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V"))
    private void auram$converted(Level world, double x, double y, double z, ItemStack result, Operation<Void> original,
                                 BlockState state, Level level, BlockPos pos, Entity input) {
        ItemStack sample = result.copy();
        original.call(world, x, y, z, result);
        if (input instanceof ItemEntity dropped && dropped.isRemoved() && dropped.getOwner() instanceof ServerPlayer player)
            OccultProgress.fire(player, sample);
    }
}
