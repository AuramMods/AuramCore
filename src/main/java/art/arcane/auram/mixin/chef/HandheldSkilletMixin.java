package art.arcane.auram.mixin.chef;

import art.arcane.auram.compat.chef.ChefProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.advancements.critereon.ConsumeItemTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vectorwing.farmersdelight.common.item.SkilletItem;

@Mixin(value = SkilletItem.class, remap = false)
abstract class HandheldSkilletMixin {
    @WrapOperation(method = "lambda$finishUsingItem$1", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/advancements/critereon/ConsumeItemTrigger;trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/advancements/critereon/ConsumeItemTrigger;m_23682_(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V")
    })
    private static void auram$finishedBatch(ConsumeItemTrigger trigger, ServerPlayer player, ItemStack skillet,
                                          Operation<Void> original, @Local(argsOnly = true) CampfireCookingRecipe recipe) {
        original.call(trigger, player, skillet);
        ChefProgress.work(player, "kitchen/pan", 12, "skillet", 0, 0);
        ChefProgress.work(player, "pan/" + recipe.getId(), 5, "skillet", 1, 20);
    }
}
