package art.arcane.auram.client.launch;

import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

import static art.arcane.auram.client.launch.ProgressSampler.Workload.CLIENT_STARTUP;
import static art.arcane.auram.client.launch.ProgressSampler.Workload.SERVER_STARTUP;

/** Tracks process startup. Splash renderers only read the published value. */
public final class LaunchProgress {
    private static final String EARLY = "auram.launch.early";
    private static final String DISPLAYED = "auram.launch.displayed";
    private static final String FINISHED = "auram.launch.finished";
    private static final String HANDOFF = "auram.launch.handoff";
    private static final AtomicLong FINISHED_AT = new AtomicLong();
    private static volatile ProgressSampler session;

    private LaunchProgress() {}

    public static synchronized void start(Path gameDirectory) {
        if (!Boolean.getBoolean(EARLY)) startWorker(gameDirectory, CLIENT_STARTUP, false, null);
    }

    public static synchronized void startServer(Path gameDirectory, boolean early) {
        if (early || !Boolean.getBoolean(EARLY)) startWorker(gameDirectory, SERVER_STARTUP, early, null);
    }

    public static synchronized void startEarly(Path gameDirectory, Runnable attachSplash) {
        startWorker(gameDirectory, CLIENT_STARTUP, true, attachSplash);
    }

    private static void startWorker(Path gameDirectory, ProgressSampler.Workload workload, boolean early,
                                    Runnable attachSplash) {
        if (session != null || gameDirectory == null) return;
        Path logs = gameDirectory.resolve("logs");
        long processStart = ProcessHandle.current().info().startInstant().orElse(Instant.EPOCH).toEpochMilli();
        var launch = new ProgressSampler(new LaunchLog(logs.resolve("latest.log"), ZoneId.systemDefault(),
                processStart), gameDirectory, workload, 0);
        session = launch;
        if (early) System.setProperty(EARLY, "true");
        var worker = Executors.newSingleThreadScheduledExecutor(task -> {
            var thread = new Thread(task, "Auram launch progress");
            thread.setDaemon(true);
            return thread;
        });
        LongSupplier endsAt = early ? () -> Long.getLong(FINISHED, 0L) : FINISHED_AT::get;
        worker.scheduleWithFixedDelay(() -> {
            try {
                if (attachSplash != null && endsAt.getAsLong() == 0 && earlySplashActive()) attachSplash.run();
                boolean running = launch.update(System.nanoTime(), endsAt, workload == CLIENT_STARTUP);
                if (attachSplash != null) System.setProperty(DISPLAYED, Float.toString(launch.displayed()));
                if (!running) worker.shutdown();
            } catch (RuntimeException | LinkageError e) {
                ProgressSampler.LOGGER.debug("Launch progress worker stopped", e);
                worker.shutdown();
            }
        }, 0, 100, TimeUnit.MILLISECONDS);
    }

    public static boolean collecting() {
        if (Boolean.getBoolean(EARLY)) return System.getProperty(FINISHED) == null;
        return session != null && FINISHED_AT.get() == 0;
    }

    public static void handOffSplash() {
        if (Boolean.getBoolean(EARLY) && !Boolean.getBoolean(HANDOFF)) System.setProperty(HANDOFF, "true");
    }

    public static boolean earlySplashActive() {
        return !Boolean.getBoolean(HANDOFF);
    }

    public static float value() {
        ProgressSampler launch = session;
        return launch != null ? launch.displayed() : Float.parseFloat(System.getProperty(DISPLAYED, "0"));
    }

    public static void finish() {
        finishAt(System.currentTimeMillis());
    }

    public static void abort() {
        finishAt(-1);
    }

    private static void finishAt(long end) {
        if (Boolean.getBoolean(EARLY)) {
            System.getProperties().putIfAbsent(FINISHED, Long.toString(end));
        } else if (session != null) {
            FINISHED_AT.compareAndSet(0, end);
        }
    }

    static double chase(double displayed, double target) {
        return displayed + Math.max(0, target - displayed) * 0.1;
    }
}
