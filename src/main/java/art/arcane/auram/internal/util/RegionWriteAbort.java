package art.arcane.auram.internal.util;

public final class RegionWriteAbort {
    private static final ThreadLocal<Boolean> DISCARDING = new ThreadLocal<>();

    private RegionWriteAbort() {}

    public static boolean isDiscarding() {
        return DISCARDING.get() == Boolean.TRUE;
    }

    public static void discardOnClose(Runnable close) {
        boolean alreadyDiscarding = isDiscarding();
        if (!alreadyDiscarding) {
            DISCARDING.set(Boolean.TRUE);
        }
        try {
            close.run();
        } finally {
            if (!alreadyDiscarding) {
                DISCARDING.remove();
            }
        }
    }
}
