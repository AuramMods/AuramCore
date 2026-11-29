package art.arcane.auram.books;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.function.Function;

/** Exposes a carried book to ordinary item use for the duration of that call. */
public final class BookHand {
    private static final ThreadLocal<BookHand> ACTIVE = new ThreadLocal<>();
    private final Inventory inventory;
    private ItemStack stack;

    private BookHand(Inventory inventory, ItemStack stack) {
        this.inventory = inventory;
        this.stack = stack;
    }

    public static <T> T with(Player player, ItemStack stack, Function<BookHand, T> use) {
        BookHand previous = ACTIVE.get();
        BookHand current = new BookHand(player.getInventory(), stack);
        ACTIVE.set(current);
        try {
            return use.apply(current);
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    public static ItemStack current(Inventory inventory) {
        BookHand hand = ACTIVE.get();
        return hand != null && hand.inventory == inventory ? hand.stack : null;
    }

    public static boolean replace(Inventory inventory, ItemStack stack) {
        BookHand hand = ACTIVE.get();
        if (hand == null || hand.inventory != inventory) return false;
        hand.stack = stack;
        return true;
    }

    public ItemStack stack() {
        return stack;
    }

    public void finishUse(Player player, boolean wasUsing) {
        // This action has no held mouse button. Continuous use belongs to the normal hand controls.
        if (!wasUsing && player.isUsingItem()) player.stopUsingItem();
    }
}
