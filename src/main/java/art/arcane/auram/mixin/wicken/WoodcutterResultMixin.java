package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.joefoxe.hexerei.container.WoodcutterContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.joefoxe.hexerei.container.WoodcutterContainer$2", remap = false)
abstract class WoodcutterResultMixin {
    @WrapOperation(method = "onTake", remap = true, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/inventory/Slot;remove(I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack wicken$cut(Slot input, int count, Operation<ItemStack> original, Player player) {
        if (!(player.containerMenu instanceof WoodcutterContainer menu)) return original.call(input, count);
        var recipe = menu.getRecipes().get(menu.getSelectedRecipeIndex());
        ItemStack paid = original.call(input, count);
        if (!paid.isEmpty() && paid.getCount() == count) {
            WickenProgress.work(player, "wood/cut", 10, "woodcutting", 1, 18);
            WickenProgress.product(player, "cut", recipe.getResultItem(player.level().registryAccess()), 5);
        }
        return paid;
    }
}
