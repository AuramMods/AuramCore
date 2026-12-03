package art.arcane.auram.smoke;

import java.util.concurrent.atomic.LongAdder;

/** Wall time spent draining vanilla's serial "worldgen" ProcessorMailbox. */
public final class WorldgenMailboxProbe {
    public static final boolean ENABLED = ChunkyBenchSmoke.ENABLED || Boolean.getBoolean("auram.smoke.mailboxTimings");
    private static final LongAdder busy = new LongAdder();
    private static final LongAdder tasks = new LongAdder();

    private WorldgenMailboxProbe() {}

    public static void drained(long nanos) {
        busy.add(nanos);
    }

    public static void task() {
        tasks.increment();
    }

    public static long busyNanos() {
        return busy.sum();
    }

    public static long tasks() {
        return tasks.sum();
    }

    public static void resetTaskCounters() {
        tasks.reset();
    }
}
