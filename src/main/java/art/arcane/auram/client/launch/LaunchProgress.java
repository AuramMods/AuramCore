package art.arcane.auram.client.launch;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Tracks one client startup. Splash renderers read the published value without doing log I/O or advancing it. */
public final class LaunchProgress {
    private static final Logger LOGGER = LogManager.getLogger("Auram Launch Progress");
    private static volatile Session session;

    private LaunchProgress() {}

    public static synchronized void start(Path gameDirectory) {
        if (session != null || gameDirectory == null) return;
        var launch = new Session(gameDirectory.resolve("logs"));
        session = launch;
        launch.worker.scheduleWithFixedDelay(launch::tick, 0, 100, TimeUnit.MILLISECONDS);
    }

    public static boolean collecting() {
        Session launch = session;
        return launch != null && launch.finishedAt == 0;
    }

    public static void handOffSplash() {
        Session launch = session;
        if (launch != null) launch.minecraftSplash = true;
    }

    public static float value() {
        Session launch = session;
        return launch == null ? 0 : launch.displayed;
    }

    public static void finish() {
        Session launch = session;
        if (launch != null && launch.finishedAt == 0) {
            launch.finishedAt = System.currentTimeMillis();
        }
    }

    public static void abort() {
        Session launch = session;
        if (launch != null && launch.finishedAt == 0) launch.finishedAt = -1;
    }

    static double chase(double displayed, double target) {
        return displayed + Math.max(0, target - displayed) * 0.1;
    }

    private static final class Session {
        final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(task -> {
            var thread = new Thread(task, "Auram launch progress");
            thread.setDaemon(true);
            return thread;
        });
        final LaunchLog log;
        final Path signaturePath;
        final LaunchSignature.Capture capture = new LaunchSignature.Capture();
        final Set<Long> candidates = new HashSet<>();
        volatile long finishedAt;
        volatile boolean minecraftSplash;
        volatile float displayed;
        LaunchSignature previous;
        double target;
        double eased;
        long nextRead;
        boolean earlySplashHandled;
        boolean saved;

        Session(Path logs) {
            long processStart = ProcessHandle.current().info().startInstant().orElse(Instant.EPOCH).toEpochMilli();
            log = new LaunchLog(logs.resolve("latest.log"), ZoneId.systemDefault(), processStart);
            signaturePath = logs.resolve("auram-launch-progress.tsv");
        }

        void tick() {
            try {
                update();
            } catch (RuntimeException | LinkageError e) {
                LOGGER.debug("Launch progress worker stopped", e);
                worker.shutdown();
            }
        }

        private void update() {
            long end = finishedAt;
            if (end < 0) {
                capture.clear();
                previous = LaunchSignature.EMPTY;
                worker.shutdown();
                return;
            }
            if (previous == null) {
                previous = LaunchSignature.EMPTY;
                try {
                    previous = LaunchSignature.read(signaturePath);
                } catch (NoSuchFileException ignored) {
                    // The first completed launch provides the baseline.
                } catch (IOException e) {
                    LOGGER.debug("Could not read the launch signature", e);
                }
            }

            if (!previous.anchors().isEmpty() && !earlySplashHandled && !minecraftSplash && end == 0) {
                earlySplashHandled = ForgeEarlyLaunchBar.tryInstall(() -> minecraftSplash ? 0 : displayed);
            }
            long now = System.nanoTime();
            if (!saved && (end > 0 || nextRead == 0 || now - nextRead >= 0)) {
                nextRead = now + TimeUnit.SECONDS.toNanos(1);
                sample();
            }
            if (end > 0 && !saved) {
                saved = true;
                try {
                    LaunchSignature completed = capture.finish(end, previous);
                    if (!completed.anchors().isEmpty()) completed.write(signaturePath);
                } catch (IOException e) {
                    LOGGER.debug("Could not save the launch signature", e);
                }
                boolean hadBaseline = !previous.anchors().isEmpty();
                capture.clear();
                previous = LaunchSignature.EMPTY;
                if (!hadBaseline) {
                    worker.shutdown();
                    return;
                }
                target = 1.0;
            }

            eased = chase(eased, target);
            displayed = (float) eased;
            if (saved && eased >= 0.999) {
                displayed = 1.0F;
                worker.shutdown();
            }
        }

        private void sample() {
            try {
                log.readNew(entry -> {
                    long end = finishedAt;
                    if (end != 0 && entry.timestamp() >= end) return;
                    capture.record(entry.timestamp(), entry.hash());
                    if (previous.progress(entry.hash()) > target) candidates.add(entry.hash());
                });
            } catch (NoSuchFileException ignored) {
                // The log may not have been opened yet.
            } catch (IOException e) {
                LOGGER.debug("Could not read new startup log lines", e);
            }
            for (long candidate : candidates) {
                if (capture.isUnique(candidate)) target = Math.max(target, previous.progress(candidate));
            }
            candidates.clear();
        }
    }
}
