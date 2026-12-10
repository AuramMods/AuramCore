package art.arcane.auram.client.performance;

/** Render-thread owned. A vanilla tick already in progress always finishes. */
public final class ClientTickBudget {
    public static final ClientTickBudget INSTANCE = new ClientTickBudget();
    private static final long BUDGET = 8_000_000L;
    private Object world;
    private int owed, ran, limit;
    private boolean offered;
    private long deadline;

    public void beginFrame() {
        ran = 0;
        deadline = 0;
        offered = false;
    }

    public int loopLimit(int vanilla, Object currentWorld, long now) {
        if (world != currentWorld) {
            owed = 0;
            world = currentWorld;
            if (offered) {
                limit = ran;
                return ran;
            }
        }
        if (world == null) {
            offered = true;
            return vanilla;
        }
        if (!offered) {
            // Vanilla already clips newly elapsed ticks to ten after a long pause.
            owed += vanilla;
            limit = Math.min(10, owed);
            offered = true;
        }
        // When deeply behind, preserve vanilla throughput so debt stays bounded.
        if (ran > 0 && owed < 10 && now - deadline >= 0) return ran;
        return limit;
    }

    public void startLoopTick(long now) {
        if (ran++ == 0) deadline = now + BUDGET;
        if (owed > 0) owed--;
    }

    public boolean timeLeft() {
        return deadline == 0 || System.nanoTime() - deadline < 0;
    }

    /** Keep one optional callback from consuming all remaining tick time. */
    public long sliceDeadline() {
        long slice = System.nanoTime() + 500_000L;
        return deadline == 0 ? slice : Math.min(slice, deadline);
    }
}
