package art.arcane.auram.mixin.butchery;

import art.arcane.auram.compat.butchery.ButcherWorkshop;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.mcreator.butchery.block.BasinBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BasinBlock.class, remap = false)
abstract class BasinTimingMixin {
    @WrapOperation(method = {"tick", "m_213897_"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;scheduleTick(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;I)V", remap = true))
    private void auram$quickerEvaporation(ServerLevel level, BlockPos pos, Block block, int delay, Operation<Void> original) {
        original.call(level, pos, block, ButcherWorkshop.basinDelay(level, pos, delay));
    }
}
