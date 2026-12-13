package art.arcane.auram.client.naturesaura;

import de.ellpeck.naturesaura.compat.Compat;
import de.ellpeck.naturesaura.items.ModItems;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.function.Predicate;

/** The first cache, eye and ocular in Nature's Aura's equipment search order for one HUD update. */
public final class HudEquipment {
    private final Predicate<ItemStack> isCache;
    public ItemStack cache = ItemStack.EMPTY;
    public ItemStack eye = ItemStack.EMPTY;
    public ItemStack ocular = ItemStack.EMPTY;

    public HudEquipment(Player player, Predicate<ItemStack> isCache) {
        this.isCache = isCache;
        if (Compat.hasCompat("curios")) {
            CuriosApi.getCuriosHelper().findFirstCurio(player, stack -> visit(stack, true));
        }
        if (complete()) return;
        Inventory inventory = player.getInventory();
        for (int i = 0, size = inventory.getContainerSize(); i < size; i++) {
            if (visit(inventory.getItem(i), i < 9)) break;
        }
    }

    private boolean visit(ItemStack stack, boolean eyeEligible) {
        if (!stack.isEmpty()) {
            if (cache.isEmpty() && isCache.test(stack)) cache = stack;
            if (eye.isEmpty() && eyeEligible && stack.getItem() == ModItems.EYE) eye = stack;
            if (ocular.isEmpty() && stack.getItem() == ModItems.EYE_IMPROVED) ocular = stack;
        }
        return complete();
    }

    private boolean complete() {
        return !cache.isEmpty() && !eye.isEmpty() && !ocular.isEmpty();
    }
}
