package art.arcane.auram.mixin.fishing;

import art.arcane.auram.compat.aquaculture.FishingProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teammetallurgy.aquaculture.item.neptunium.NeptuniumHoe;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NeptuniumHoe.class)
abstract class TillingMixin {
    @WrapOperation(method = "useOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean auram$tilled(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original, UseOnContext context) {
        boolean accepted = original.call(level, pos, state, flags);
        if (accepted) FishingProgress.work(context.getPlayer(), "deepwater/till", 9, "tilling", 1, 10);
        return accepted;
    }
}
