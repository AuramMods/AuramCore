package art.arcane.auram.mixin.impact;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Objects;

@Mixin(value = ForgeHooksClient.class, remap = false)
abstract class HeldItemRefreshMixin {
    @WrapOperation(method = "shouldCauseReequipAnimation", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/Item;shouldCauseReequipAnimation(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Z)Z"))
    private static boolean auram$refreshHeldItemInPlace(Item item, ItemStack before, ItemStack after,
                                                       boolean slotChanged, Operation<Boolean> original) {
        if (!slotChanged && ItemStack.isSameItem(before, after) && before.getCount() == after.getCount()
                && !Objects.equals(before.getTag(), after.getTag())) {
            return false;
        }
        return original.call(item, before, after, slotChanged);
    }
}
