package art.arcane.auram.smoke;

import net.minecraft.util.thread.ProcessorMailbox;

/** Wall time spent executing tasks on the overworld's serial worldgen mailbox. */
public final class WorldgenMailboxProbe {
    public static final boolean ENABLED = ChunkyBenchSmoke.ENABLED || Boolean.getBoolean("auram.smoke.mailboxTimings");
    private static volatile ProcessorMailbox<?> mailbox;
    private static long busy;
    private static long started;
    private static long tasks;

    private WorldgenMailboxProbe() {}

    public static void observe(ProcessorMailbox<?> overworldMailbox) {
        mailbox = overworldMailbox;
    }

    public static boolean observes(Object processor) {
        return mailbox == processor;
    }

    public static synchronized void startTask() {
        started = System.nanoTime();
    }

    public static synchronized void finishTask() {
        busy += System.nanoTime() - started;
        started = 0;
        tasks++;
    }

    public static synchronized Snapshot snapshot() {
        long now = System.nanoTime();
        return new Snapshot(now, busy + (started == 0 ? 0 : now - started), tasks);
    }

    public record Snapshot(long timeNanos, long busyNanos, long tasks) {}
}
