package art.arcane.auram.origin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

final class OriginCurios {
    private OriginCurios() {}

    static boolean equip(ServerPlayer player, ItemStack stack) {
        var inventory = CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if (inventory == null) return false;
        for (var slot : inventory.getCurios().values()) {
            var stacks = slot.getStacks();
            for (int index = 0; index < stacks.getSlots(); index++) {
                if (stacks.getStackInSlot(index).isEmpty() && stacks.insertItem(index, stack, false).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }
}
