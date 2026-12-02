package art.arcane.auram.client.jei;

import mezz.jei.common.util.StackHelper;
import mezz.jei.library.plugins.vanilla.ingredients.ItemStackListFactory;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Supplier;

public final class JeiVanillaIngredients {
    private static boolean planning;
    private static List<ItemStack> prepared;

    private JeiVanillaIngredients() {}

    public static List<ItemStack> prepare(StackHelper stackHelper) {
        planning = true;
        try {
            return ItemStackListFactory.create(stackHelper);
        } finally {
            planning = false;
        }
    }

    public static boolean isPlanning() {
        return planning;
    }

    public static List<ItemStack> prepared() {
        return prepared;
    }

    public static <T> T withPrepared(List<ItemStack> items, Supplier<T> registration) {
        prepared = items;
        try {
            return registration.get();
        } finally {
            prepared = null;
        }
    }
}
