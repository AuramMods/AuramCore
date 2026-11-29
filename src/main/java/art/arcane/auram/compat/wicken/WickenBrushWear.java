package art.arcane.auram.compat.wicken;

import net.minecraft.world.item.ItemStack;

public final class WickenBrushWear {
    private static final ThreadLocal<ItemStack> PRESERVED_BRUSH = new ThreadLocal<>();

    private WickenBrushWear() {}

    public static void preserve(ItemStack brush, Runnable nativeWearStep) {
        ItemStack previous = PRESERVED_BRUSH.get();
        PRESERVED_BRUSH.set(brush);
        try {
            nativeWearStep.run();
        } finally {
            if (previous == null) PRESERVED_BRUSH.remove();
            else PRESERVED_BRUSH.set(previous);
        }
    }

    public static boolean preserves(ItemStack stack) {
        return PRESERVED_BRUSH.get() == stack;
    }
}
