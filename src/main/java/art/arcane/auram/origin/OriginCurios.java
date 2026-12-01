package art.arcane.auram.origin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

final class OriginCurios {
    private OriginCurios() {}

    static ItemStack equip(ServerPlayer player, ItemStack remaining) {
        var inventory = CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if (inventory == null) return remaining;
        for (var slot : inventory.getCurios().values()) {
            var stacks = slot.getStacks();
            for (int index = 0; index < stacks.getSlots(); index++) {
                if (stacks.getStackInSlot(index).isEmpty()) {
                    remaining = stacks.insertItem(index, remaining, false);
                    if (remaining.isEmpty()) return ItemStack.EMPTY;
                }
            }
        }
        return remaining;
    }
}
