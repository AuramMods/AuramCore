package art.arcane.auram.client.performance;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/** Each activity admits one job across all worlds, including jobs retiring after a teleport. */
public enum VisualWorkers {
    AMBIENCE, CLOUDS, VAPOR_TERRAIN;

    private static final Executor POOL = Executors.newCachedThreadPool(task -> {
        Thread thread = new Thread(task, "Auram visual scan");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    private final AtomicBoolean busy = new AtomicBoolean();

    public <T> CompletableFuture<T> trySubmit(Supplier<T> work) {
        if (!busy.compareAndSet(false, true)) return null;
        return CompletableFuture.supplyAsync(() -> {
            try {
                return work.get();
            } finally {
                busy.set(false);
            }
        }, POOL);
    }
}
