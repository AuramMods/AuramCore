package art.arcane.auram.mixin.mysticism;

import art.arcane.auram.compat.mysticism.MysticismAdaptations;
import art.arcane.auram.compat.mysticism.MysticismContributions;
import com.blakebr0.mysticalagriculture.tileentity.InfusionAltarTileEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = InfusionAltarTileEntity.class, remap = false)
abstract class InfusionWorkMixin {
    @ModifyConstant(method = "tick", constant = @Constant(intValue = 100), require = 1)
    private static int auram$focusInfusion(int ticks, Level level, BlockPos pos, BlockState state, InfusionAltarTileEntity altar) {
        var player = MysticismContributions.operator(altar, altar.getInventory().getStackInSlot(0));
        int focusedTicks = MysticismAdaptations.benefit(player, MysticismAdaptations.Perk.INFUSE);
        return focusedTicks > 0 ? Math.min(ticks, focusedTicks) : ticks;
    }
}
