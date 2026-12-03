package art.arcane.auram.util;

/** Marks dispatched work independently of later config reloads. */
public final class ParallelWorldgenWork {
    private static final ThreadLocal<Boolean> ACTIVE = new ThreadLocal<>();

    private ParallelWorldgenWork() {
    }

    public static boolean isActive() {
        return ACTIVE.get() == Boolean.TRUE;
    }

    public static void run(Runnable task) {
        if (isActive()) {
            task.run();
            return;
        }
        ACTIVE.set(Boolean.TRUE);
        try {
            task.run();
        } finally {
            ACTIVE.remove();
        }
    }
}
