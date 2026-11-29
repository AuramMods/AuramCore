package art.arcane.auram.mixin.chef;

import art.arcane.auram.compat.chef.ChefProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vectorwing.farmersdelight.common.block.CookingPotBlock;
import vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity;

@Mixin(value = CookingPotBlock.class, remap = false)
abstract class CookingPotBlockMixin {
    @WrapOperation(method = {"use", "m_6227_"}, at = @At(value = "INVOKE",
            target = "Lvectorwing/farmersdelight/common/block/entity/CookingPotBlockEntity;useHeldItemOnMeal(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack auram$handServing(CookingPotBlockEntity pot, ItemStack container, Operation<ItemStack> original,
                                       @Local(argsOnly = true) Player actor) {
        var served = original.call(pot, container);
        if (actor instanceof ServerPlayer player) ChefProgress.potMeal(player, served);
        return served;
    }
}
