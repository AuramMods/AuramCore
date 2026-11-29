package art.arcane.auram.mixin.chef;

import art.arcane.auram.compat.chef.ChefProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vectorwing.farmersdelight.common.block.entity.container.CookingPotResultSlot;

@Mixin(value = CookingPotResultSlot.class, remap = false)
abstract class CookingPotResultMixin {
    @Shadow @Final private Player player;

    @WrapMethod(method = {"remove", "m_6201_"})
    private ItemStack auram$servedByMenu(int amount, Operation<ItemStack> original) {
        var served = original.call(amount);
        if (player instanceof ServerPlayer actor) ChefProgress.potMeal(actor, served);
        return served;
    }
}
