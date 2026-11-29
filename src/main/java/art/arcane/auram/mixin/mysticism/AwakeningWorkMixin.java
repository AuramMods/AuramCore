package art.arcane.auram.mixin.mysticism;

import art.arcane.auram.compat.mysticism.MysticismAdaptations;
import art.arcane.auram.compat.mysticism.MysticismContributions;
import com.blakebr0.mysticalagriculture.api.crafting.IAwakeningRecipe;
import com.blakebr0.mysticalagriculture.tileentity.AwakeningAltarTileEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = AwakeningAltarTileEntity.class, remap = false)
abstract class AwakeningWorkMixin {
    // Match the author's four-per-group bound for the 1.20.1 altar.
    @WrapOperation(method = "getPedestalCollections", at = @At(value = "INVOKE",
            target = "Ljava/util/List;add(Ljava/lang/Object;)Z"), require = 2)
    private boolean auram$limitAltarInputs(List<?> group, Object tile, Operation<Boolean> original) {
        return group.size() < 4 && original.call(group, tile);
    }

    @WrapOperation(method = "tick", at = {
            @At(value = "INVOKE", target = "Lcom/blakebr0/mysticalagriculture/api/crafting/IAwakeningRecipe;getRemainingItems(Lnet/minecraft/world/Container;)Lnet/minecraft/core/NonNullList;"),
            @At(value = "INVOKE", target = "Lcom/blakebr0/mysticalagriculture/api/crafting/IAwakeningRecipe;m_7457_(Lnet/minecraft/world/Container;)Lnet/minecraft/core/NonNullList;")
    }, require = 1)
    private static NonNullList<ItemStack> auram$preserveEssences(IAwakeningRecipe recipe, Container inventory,
                                                                Operation<NonNullList<ItemStack>> original, Level level,
                                                                BlockPos pos, BlockState state, AwakeningAltarTileEntity altar) {
        var remaining = original.call(recipe, inventory);
        var player = MysticismContributions.operator(altar, altar.getInventory().getStackInSlot(0));
        int bonus = MysticismAdaptations.benefit(player, MysticismAdaptations.Perk.AWAKEN);
        if (bonus == 0) return remaining;

        for (int slot = 5; slot < Math.min(inventory.getContainerSize(), remaining.size()); slot++) {
            var before = inventory.getItem(slot);
            var after = remaining.get(slot);
            if (before.isEmpty() || !after.isEmpty() && !ItemStack.isSameItemSameTags(before, after)) continue;
            int spent = before.getCount() - after.getCount();
            if (spent > 0) {
                int restored = spent * bonus / 100;
                if (restored > 0) remaining.set(slot, before.copyWithCount(after.getCount() + restored));
            }
        }
        return remaining;
    }
}
