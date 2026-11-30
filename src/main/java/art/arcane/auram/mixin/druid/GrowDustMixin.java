package art.arcane.auram.mixin.druid;

import art.arcane.auram.compat.rootsclassic.DruidProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import elucent.rootsclassic.item.GrowthPowderItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GrowthPowderItem.class)
abstract class GrowDustMixin {
    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", remap = false,
            target = "Lelucent/rootsclassic/item/GrowthPowderItem;applyGrowthHere(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean auram$growth(Level level, BlockPos pos, Operation<Boolean> original, UseOnContext context) {
        var before = level.getBlockState(pos);
        boolean result = original.call(level, pos);
        if (result && level.getBlockState(pos) != before)
            DruidProgress.work(context.getPlayer(), "growth/powder", 8, "growth", 1, 12);
        return result;
    }
}
