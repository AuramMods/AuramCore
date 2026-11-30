package art.arcane.auram.client.launch;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

record LaunchSignature(long durationMillis, Map<Long, Long> anchors) {
    static final LaunchSignature EMPTY = new LaunchSignature(0, Map.of());
    private static final String HEADER = "auram-launch-v1\t";

    double progress(long hash) {
        Long millis = anchors.get(hash);
        return millis == null ? 0.0 : (double) millis / durationMillis;
    }

    static LaunchSignature read(Path path) throws IOException {
        try (var reader = Files.newBufferedReader(path)) {
            String header = reader.readLine();
            if (header == null || !header.startsWith(HEADER)) return EMPTY;
            long duration = Long.parseLong(header.substring(HEADER.length()));
            if (duration <= 0) return EMPTY;
            Map<Long, Long> anchors = new HashMap<>();
            for (String line; (line = reader.readLine()) != null; ) {
                int tab = line.indexOf('\t');
                if (tab < 0) return EMPTY;
                long elapsed = Long.parseLong(line.substring(0, tab));
                long hash = Long.parseUnsignedLong(line.substring(tab + 1), 16);
                if (elapsed < 0 || elapsed >= duration || anchors.putIfAbsent(hash, elapsed) != null) return EMPTY;
            }
            return new LaunchSignature(duration, anchors);
        } catch (NumberFormatException e) {
            return EMPTY;
        }
    }

    void write(Path path) throws IOException {
        Path temp = Files.createTempFile(path.getParent(), "auram-launch-progress-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temp)) {
                writer.write(HEADER + durationMillis);
                writer.newLine();
                var sorted = new ArrayList<>(anchors.entrySet());
                sorted.sort(Map.Entry.<Long, Long>comparingByValue().thenComparing(Map.Entry.comparingByKey()));
                for (var anchor : sorted) {
                    writer.write(anchor.getValue() + "\t" + Long.toUnsignedString(anchor.getKey(), 16));
                    writer.newLine();
                }
            }
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    static final class Capture {
        private static final int LIMIT_PER_SECOND = 50;
        private final Map<Long, Observation> observations = new HashMap<>();
        private final Map<Long, Integer> perSecond = new HashMap<>();
        private long firstMillis;

        Capture() {
            this(Long.MIN_VALUE);
        }

        Capture(long firstMillis) {
            this.firstMillis = firstMillis;
        }

        void record(long timestamp, long hash) {
            record(timestamp, hash, false);
        }

        void record(long timestamp, long hash, boolean checkpoint) {
            if (firstMillis == Long.MIN_VALUE) firstMillis = timestamp;
            long elapsed = Math.max(0, timestamp - firstMillis);
            Observation prior = observations.get(hash);
            if (prior != null) {
                prior.repeated = true;
                return;
            }
            long second = elapsed / 1000;
            int count = perSecond.getOrDefault(second, 0);
            boolean sampled = checkpoint || count < LIMIT_PER_SECOND;
            if (sampled && !checkpoint) perSecond.put(second, count + 1);
            // Track repeats even if either occurrence was outside the sampling limit.
            observations.put(hash, new Observation(elapsed, sampled));
        }

        boolean isUnique(long hash) {
            return !observations.get(hash).repeated;
        }

        LaunchSignature finish(long completedAt, LaunchSignature previous) {
            if (firstMillis == Long.MIN_VALUE || completedAt <= firstMillis) return EMPTY;
            long duration = completedAt - firstMillis;
            long blendedDuration = previous.anchors.isEmpty() ? duration : midpoint(previous.durationMillis, duration);
            Map<Long, Long> anchors = new HashMap<>();
            for (var entry : observations.entrySet()) {
                Observation observed = entry.getValue();
                if (observed.repeated || !observed.sampled || observed.elapsed >= duration) continue;
                Long oldElapsed = previous.anchors.get(entry.getKey());
                long adjusted = oldElapsed == null
                        ? Math.round((double) observed.elapsed / duration * blendedDuration)
                        : midpoint(oldElapsed, observed.elapsed);
                anchors.put(entry.getKey(), Math.min(adjusted, blendedDuration - 1));
            }
            return new LaunchSignature(blendedDuration, anchors);
        }

        void clear() {
            observations.clear();
            perSecond.clear();
        }

        private static long midpoint(long a, long b) {
            return a / 2 + b / 2 + (a % 2 + b % 2) / 2;
        }

        private static final class Observation {
            final long elapsed;
            final boolean sampled;
            boolean repeated;

            Observation(long elapsed, boolean sampled) {
                this.elapsed = elapsed;
                this.sampled = sampled;
            }
        }
    }
}
