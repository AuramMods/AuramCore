package art.arcane.auram.mixin.druid;

import art.arcane.auram.compat.rootsclassic.DruidAdaptations;
import art.arcane.auram.compat.rootsclassic.DruidProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import elucent.rootsclassic.block.imbuer.ImbuerBlockEntity;
import elucent.rootsclassic.registry.RootsRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ImbuerBlockEntity.class)
abstract class ImbuerMixin {
    @WrapOperation(method = "activate", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraftforge/items/ItemStackHandler;setStackInSlot(ILnet/minecraft/world/item/ItemStack;)V"))
    private void auram$powderOwner(ItemStackHandler inventory, int slot, ItemStack stack, Operation<Void> original,
                                   Level level, BlockPos pos, BlockState state, Player operator) {
        var imbuer = (ImbuerBlockEntity) (Object) this;
        boolean wasPowder = inventory.getStackInSlot(slot).is(RootsRegistry.SPELL_POWDER.get());
        original.call(inventory, slot, stack);
        if (stack.is(RootsRegistry.SPELL_POWDER.get())) DruidProgress.setActor(imbuer, operator);
        else if (wasPowder && stack.isEmpty()) DruidProgress.setActor(imbuer, null);
    }

    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean auram$boundStaff(Level world, Entity result, Operation<Boolean> original,
                                            Level level, BlockPos pos, BlockState state, ImbuerBlockEntity imbuer) {
        var player = DruidProgress.actor(imbuer);
        boolean validStaff = result instanceof ItemEntity item && DruidProgress.namedSpell(item.getItem()) != null;
        if (validStaff) {
            int uses = DruidAdaptations.benefit(player, DruidAdaptations.Perk.STAFF);
            if (uses > 0) {
                var tag = ((ItemEntity) result).getItem().getOrCreateTag();
                tag.putInt("maxUses", tag.getInt("maxUses") + uses);
                tag.putInt("uses", tag.getInt("uses") + uses);
            }
        }
        boolean added = original.call(world, result);
        if (added && validStaff) DruidProgress.work(player, "imbue/completed", 12, "imbuing", 1, 14);
        DruidProgress.setActor(imbuer, null);
        return added;
    }
}
