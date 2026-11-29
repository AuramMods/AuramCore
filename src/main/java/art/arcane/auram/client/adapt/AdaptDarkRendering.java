package art.arcane.auram.client.adapt;

public final class AdaptDarkRendering {
    private static final ThreadLocal<Boolean> ACTIVE = new ThreadLocal<>();

    private AdaptDarkRendering() {}

    public static boolean active() {
        return Boolean.TRUE.equals(ACTIVE.get());
    }

    public static void draw(Runnable render) {
        if (active()) {
            render.run();
            return;
        }
        ACTIVE.set(true);
        try {
            render.run();
        } finally {
            ACTIVE.remove();
        }
    }
}
