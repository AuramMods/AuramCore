package art.arcane.auram.mixin.mysticism;

import art.arcane.auram.compat.mysticism.MysticismAdaptations;
import art.arcane.auram.compat.mysticism.MysticismContributions;
import com.blakebr0.mysticalagriculture.tileentity.ReprocessorTileEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.blakebr0.cucumber.inventory.BaseItemStackHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ReprocessorTileEntity.class, remap = false)
abstract class ReprocessorWorkMixin {
    @WrapOperation(method = "tick", at = {
            @At(value = "INVOKE", target = "Lcom/blakebr0/mysticalagriculture/tileentity/ReprocessorTileEntity;getFuelUsage()I", ordinal = 1),
            @At(value = "INVOKE", target = "Lcom/blakebr0/mysticalagriculture/tileentity/ReprocessorTileEntity;getFuelUsage()I", ordinal = 2)
    }, require = 2)
    private static int auram$reduceBatchCost(ReprocessorTileEntity station, Operation<Integer> original) {
        int base = original.call(station);
        var player = MysticismContributions.operator(station, station.getInventory().getStackInSlot(0));
        int percent = MysticismAdaptations.benefit(player, MysticismAdaptations.Perk.RECYCLE);
        return base > 0 ? Math.max(1, base - base * percent / 100) : base;
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/blakebr0/cucumber/inventory/BaseItemStackHandler;setStackInSlot(ILnet/minecraft/world/item/ItemStack;)V"), require = 1)
    private static void auram$maintainPaidBatch(BaseItemStackHandler inventory, int slot, ItemStack remaining,
                                                Operation<Void> original, Level level, BlockPos pos, BlockState state,
                                                ReprocessorTileEntity machine) {
        ItemStack before = slot == 0 ? inventory.getStackInSlot(0) : ItemStack.EMPTY;
        original.call(inventory, slot, remaining);
        if (slot == 0) MysticismContributions.keepConsumedBatch(machine, before, inventory.getStackInSlot(0));
    }

}
