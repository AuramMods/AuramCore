package art.arcane.auram.client.jei;

import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

record JeiWorkBudget(long startNanos, long smoothNanos, boolean joining) {
    static final long JOIN_NANOS = TimeUnit.SECONDS.toNanos(10);
    static final long IDLE_NANOS = TimeUnit.MILLISECONDS.toNanos(50);

    boolean canContinue(long now, boolean requested, BooleanSupplier idle) {
        long elapsed = now - startNanos;
        return requested || elapsed < smoothNanos
                || (joining && elapsed < JOIN_NANOS)
                || (elapsed < IDLE_NANOS && idle.getAsBoolean());
    }
}
