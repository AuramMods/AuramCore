package art.arcane.auram.compat.industrialforegoing;

import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** Isolates StoneWork crafting lookups to one client recipe registration. */
public final class StoneWorkRecipeLookup {
    private static final ThreadLocal<Registration> ACTIVE = new ThreadLocal<>();

    private StoneWorkRecipeLookup() {}

    public static void duringRegistration(Runnable register) {
        new Registration().withCache(() -> {
            register.run();
            return null;
        });
    }

    public static HashMap<ItemStack, ItemStack> positiveResults(HashMap<ItemStack, ItemStack> shared) {
        var registration = ACTIVE.get();
        return registration == null ? shared : registration.positive;
    }

    public static Optional<? extends Recipe<?>> find(RecipeManager recipes, Container grid, Level level,
                                                      Supplier<Optional<? extends Recipe<?>>> original) {
        var registration = ACTIVE.get();
        if (registration == null) return original.get();
        var misses = registration.misses;

        // CraftingUtils.findOutput fills every slot with a copy of this stack.
        ItemStack input = grid.getItem(0);
        var query = new Query(recipes, level, grid.getContainerSize(), input.getItem(), input.getCount());
        ItemStack previous = misses.get(query);
        if (previous != null && ItemStack.matches(input, previous)) {
            return Optional.empty();
        }

        Optional<? extends Recipe<?>> result = original.get();
        if (result.isEmpty() && previous == null) misses.put(query, input.copy());
        return result;
    }

    public static final class Registration {
        // Industrial Foregoing's static results can be changed by its integrated server
        // between client work slices. The JEI walk owns an independent set of results.
        private final HashMap<ItemStack, ItemStack> positive = new HashMap<>();
        private final Map<Query, ItemStack> misses = new HashMap<>();

        public <T> T withCache(Supplier<T> action) {
            Registration previous = ACTIVE.get();
            ACTIVE.set(this);
            try {
                return action.get();
            } finally {
                if (previous == null) ACTIVE.remove();
                else ACTIVE.set(previous);
            }
        }
    }

    private record Query(RecipeManager recipes, Level level, int slots, Item item, int count) {}
}
