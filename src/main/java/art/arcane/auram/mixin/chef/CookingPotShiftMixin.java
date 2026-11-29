package art.arcane.auram.mixin.chef;

import art.arcane.auram.compat.chef.ChefProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity;
import vectorwing.farmersdelight.common.block.entity.container.CookingPotMenu;

@Mixin(value = CookingPotMenu.class, remap = false)
abstract class CookingPotShiftMixin {
    @WrapMethod(method = {"quickMoveStack", "m_7648_"})
    private ItemStack auram$collectedMeals(Player actor, int slot, Operation<ItemStack> original) {
        var served = original.call(actor, slot);
        if (slot == CookingPotBlockEntity.OUTPUT_SLOT && actor instanceof ServerPlayer player) {
            ChefProgress.potMeal(player, served);
        }
        return served;
    }
}
