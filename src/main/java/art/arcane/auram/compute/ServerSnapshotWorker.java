package art.arcane.auram.compute;

import art.arcane.auram.Auram;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Owner-tick admission and collection; only the detached callable runs on the compute thread. */
@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class ServerSnapshotWorker {
    private static final Map<MinecraftServer, ServerSnapshotWorker> SERVERS = new IdentityHashMap<>();
    private static final int JOBS = 16;
    private static final int BYTES = 2 * 1024 * 1024;
    private final AtomicInteger reservedBytes = new AtomicInteger();
    private final AtomicInteger reservedJobs = new AtomicInteger();
    private final ArrayList<Job<?>> jobs = new ArrayList<>(JOBS);
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(JOBS), action -> {
            Thread thread = new Thread(action, "Auram snapshot compute");
            thread.setDaemon(true);
            thread.setPriority(Thread.MIN_PRIORITY);
            return thread;
        });

    private ServerSnapshotWorker() {}

    /**
     * Versioned entry point for optional integrations. Call from the server tick with detached
     * input and a conservative byte reservation for both input and output. A null return declines
     * admission. The owner must consume or cancel every accepted future.
     */
    public static <T> Future<T> offerV1(MinecraftServer server, int bytes, boolean firstVisible,
                                        boolean underPressure, Callable<T> compute) {
        if (!server.isSameThread() || server.isStopped() || bytes <= 0 || bytes > BYTES) return null;
        var worker = SERVERS.computeIfAbsent(server, ignored -> new ServerSnapshotWorker());
        return worker.offer(bytes, firstVisible, underPressure, compute);
    }

    private <T> Future<T> offer(int bytes, boolean firstVisible, boolean underPressure, Callable<T> compute) {
        int countLimit = firstVisible ? JOBS : underPressure ? 2 : JOBS - 2;
        int byteLimit = firstVisible ? BYTES : underPressure ? BYTES / 4 : BYTES - BYTES / 8;
        if (reservedJobs.get() >= countLimit || bytes > byteLimit - reservedBytes.get()) return null;
        // Only the owner admits jobs. Other threads can only return capacity.
        reservedJobs.incrementAndGet();
        reservedBytes.addAndGet(bytes);
        var job = new Job<>(compute, bytes);
        jobs.add(job);
        executor.execute(job); // FIFO keeps accepted refreshes ahead of later arrivals.
        return job;
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        var worker = SERVERS.remove(event.getServer());
        if (worker == null) return;
        for (var job : new ArrayList<>(worker.jobs)) job.cancel(false);
        worker.executor.shutdownNow();
    }

    private final class Job<T> extends FutureTask<T> {
        private final int bytes;
        // One share for the callable, another for the owner holding its result.
        private final AtomicInteger shares = new AtomicInteger(2);

        Job(Callable<T> compute, int bytes) {
            super(compute);
            this.bytes = bytes;
        }

        @Override public void run() {
            try {
                super.run();
            } finally {
                releaseShare();
            }
        }

        private void releaseShare() {
            if (shares.decrementAndGet() == 0) {
                reservedBytes.addAndGet(-bytes);
                reservedJobs.decrementAndGet();
            }
        }

        private void collected() {
            if (jobs.remove(this)) releaseShare();
        }

        @Override public boolean cancel(boolean interrupt) {
            collected();
            return super.cancel(interrupt);
        }

        @Override public T get() throws InterruptedException, ExecutionException {
            try { return super.get(); }
            finally { if (isDone()) collected(); }
        }

        @Override public T get(long time, TimeUnit unit)
                throws InterruptedException, ExecutionException, TimeoutException {
            try { return super.get(time, unit); }
            finally { if (isDone()) collected(); }
        }

    }
}
