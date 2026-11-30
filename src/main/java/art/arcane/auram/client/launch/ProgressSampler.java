package art.arcane.auram.client.launch;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

final class ProgressSampler {
    static final Logger LOGGER = LogManager.getLogger(LaunchLog.PROGRESS_LOGGER);

    enum Workload {
        CLIENT_STARTUP("auram-launch-progress.tsv", "Launch", 5),
        SERVER_STARTUP("auram-server-startup-progress.tsv", "Server startup", 1),
        SERVER_JOIN("auram-server-join-progress.tsv", "Server join", 0),
        WORLD_CREATE("auram-world-create-progress.tsv", "World creation", 0),
        WORLD_LOAD("auram-world-load-progress.tsv", "World load", 0);

        final String fileName;
        final String label;
        final long reportInterval;

        Workload(String fileName, String label, int reportSeconds) {
            this.fileName = fileName;
            this.label = label;
            reportInterval = TimeUnit.SECONDS.toNanos(reportSeconds);
        }
    }

    private final LaunchLog log;
    private final Path signaturePath;
    private final Path seedPath;
    private final Workload workload;
    private final long startedAt;
    private final LaunchSignature.Capture capture;
    private final Set<Long> candidates = new HashSet<>();
    private final ConcurrentLinkedQueue<LaunchLog.Entry> checkpoints = new ConcurrentLinkedQueue<>();
    private LaunchSignature previous;
    private double target;
    private double eased;
    private volatile float displayed;
    private long nextRead;
    private long nextReport;
    private boolean saved;

    ProgressSampler(LaunchLog log, Path gameDirectory, Workload workload, long startedAt) {
        this.log = log;
        this.workload = workload;
        this.startedAt = startedAt;
        signaturePath = gameDirectory.resolve("logs").resolve(workload.fileName);
        seedPath = gameDirectory.resolve("config/auram/loading-progress").resolve(workload.fileName);
        capture = new LaunchSignature.Capture(startedAt == 0 ? Long.MIN_VALUE : startedAt);
    }

    float displayed() {
        return displayed;
    }

    void checkpoint(String name, long millis) {
        checkpoints.add(new LaunchLog.Entry(millis, LaunchLog.hash("auram-load-checkpoint", name)));
    }

    /** Returns whether the worker should schedule another update. */
    boolean update(long now, LongSupplier endsAt, boolean finishAnimation) {
        long end = endsAt.getAsLong();
        if (end < 0) return false;
        if (previous == null) {
            previous = readSignature(signaturePath);
            if (previous.anchors().isEmpty()) previous = readSignature(seedPath);
        }

        if (!saved && (end > 0 || nextRead == 0 || now - nextRead >= 0)) {
            nextRead = now + TimeUnit.SECONDS.toNanos(1);
            sample(endsAt);
        }
        if (end > 0 && !saved) {
            saved = true;
            try {
                LaunchSignature completed = capture.finish(end, previous);
                if (!completed.anchors().isEmpty()) completed.write(signaturePath);
            } catch (IOException e) {
                LOGGER.debug("Could not save the {} signature", workload.label, e);
            }
            boolean hadBaseline = !previous.anchors().isEmpty();
            capture.clear();
            previous = LaunchSignature.EMPTY;
            if (workload == Workload.SERVER_STARTUP) {
                LOGGER.info("Server startup progress: 100.0% (ready)");
            }
            if (!finishAnimation || !hadBaseline) return false;
            target = 1.0;
        }

        eased = LaunchProgress.chase(eased, target);
        displayed = saved && eased >= 0.999 ? 1.0F : (float) eased;
        if (end == 0 && workload.reportInterval > 0 && (nextReport == 0 || now - nextReport >= 0)) {
            nextReport = now + workload.reportInterval;
            LOGGER.info(String.format(Locale.ROOT, "%s progress: %.1f%% estimated, %.1f%% shown",
                    workload.label, target * 100, displayed * 100));
        }
        return displayed < 1.0F;
    }

    private LaunchSignature readSignature(Path path) {
        try {
            return LaunchSignature.read(path);
        } catch (NoSuchFileException ignored) {
            return LaunchSignature.EMPTY;
        } catch (IOException e) {
            LOGGER.debug("Could not read the {} signature at {}", workload.label, path, e);
            return LaunchSignature.EMPTY;
        }
    }

    private void sample(LongSupplier endsAt) {
        try {
            log.readNew(startedAt, endsAt, entry -> observe(entry, 0, false));
        } catch (NoSuchFileException ignored) {
            // The log may not have been opened yet.
        } catch (IOException e) {
            LOGGER.debug("Could not read new {} log lines", workload.label, e);
        }
        for (LaunchLog.Entry checkpoint; (checkpoint = checkpoints.poll()) != null; ) {
            observe(checkpoint, endsAt.getAsLong(), true);
        }
        for (long candidate : candidates) {
            if (capture.isUnique(candidate)) target = Math.max(target, previous.progress(candidate));
        }
        candidates.clear();
    }

    private void observe(LaunchLog.Entry entry, long end, boolean checkpoint) {
        if (end < 0 || (end > 0 && entry.timestamp() >= end)) return;
        capture.record(entry.timestamp(), entry.hash(), checkpoint);
        if (previous.progress(entry.hash()) > target) candidates.add(entry.hash());
    }
}
