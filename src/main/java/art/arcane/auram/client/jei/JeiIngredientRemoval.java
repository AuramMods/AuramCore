package art.arcane.auram.client.jei;

import java.util.LinkedHashSet;
import java.util.Set;

/** Coalesces ingredient grid refreshes during a synchronous JEI removal batch. */
public final class JeiIngredientRemoval {
    private static final ThreadLocal<Set<Runnable>> REFRESHES = new ThreadLocal<>();

    private JeiIngredientRemoval() {}

    public static void run(Runnable remove) {
        if (REFRESHES.get() != null) {
            remove.run();
            return;
        }
        Set<Runnable> refreshes = new LinkedHashSet<>();
        REFRESHES.set(refreshes);
        try {
            remove.run();
        } finally {
            REFRESHES.remove();
            refreshes.forEach(Runnable::run);
        }
    }

    public static void refresh(Runnable refresh) {
        Set<Runnable> refreshes = REFRESHES.get();
        if (refreshes == null) {
            refresh.run();
        } else {
            refreshes.add(refresh);
        }
    }
}
