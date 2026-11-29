package art.arcane.auram.mixin.mysticism;

import art.arcane.auram.compat.mysticism.MysticismContributions;
import art.arcane.auram.compat.mysticism.MysticismProgress;
import com.blakebr0.mysticalagriculture.tileentity.SouliumSpawnerTileEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.blakebr0.cucumber.inventory.BaseItemStackHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SouliumSpawnerTileEntity.class, remap = false)
abstract class SpawnerWorkMixin {
    @WrapOperation(method = "attemptSpawn", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_7967_(Lnet/minecraft/world/entity/Entity;)Z")
    }, require = 1)
    private boolean auram$noteSuccessfulSpawn(Level level, Entity entity, Operation<Boolean> original) {
        boolean accepted = original.call(level, entity);
        if (accepted) {
            var station = (SouliumSpawnerTileEntity) (Object) this;
            var player = MysticismContributions.operator(station, station.getInventory().getStackInSlot(0));
            MysticismProgress.work(player, "machine/spawned", 20, "spawning", 2, 26);
        }
        return accepted;
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/blakebr0/cucumber/inventory/BaseItemStackHandler;setStackInSlot(ILnet/minecraft/world/item/ItemStack;)V"), require = 1)
    private static void auram$maintainPaidBatch(BaseItemStackHandler inventory, int slot, ItemStack remaining,
                                                Operation<Void> original, Level level, BlockPos pos, BlockState state,
                                                SouliumSpawnerTileEntity machine) {
        ItemStack before = slot == 0 ? inventory.getStackInSlot(0) : ItemStack.EMPTY;
        original.call(inventory, slot, remaining);
        if (slot == 0) MysticismContributions.keepConsumedBatch(machine, before, inventory.getStackInSlot(0));
    }

}
