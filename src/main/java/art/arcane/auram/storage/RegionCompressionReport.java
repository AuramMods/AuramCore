package art.arcane.auram.storage;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;

final class RegionCompressionReport {
    private record Saved(long chunks, long bytes) {
        static final Saved NONE = new Saved(0, 0);

        Saved plus(Saved other) {
            return new Saved(chunks + other.chunks, bytes + other.bytes);
        }
    }

    private long totalBytes = -1;
    private Map<String, Long> dimensionBytes = Map.of();
    private final Map<String, Saved> completed = new HashMap<>();

    synchronized void inventory(long bytes, Map<String, Long> dimensions) {
        totalBytes = bytes;
        dimensionBytes = new HashMap<>(dimensions);
    }

    synchronized void completed(String dimension, int chunks, long bytes) {
        completed.merge(dimension, new Saved(chunks, bytes), Saved::plus);
        if (totalBytes >= 0) {
            totalBytes = Math.max(0, totalBytes - bytes);
            dimensionBytes.computeIfPresent(dimension, (key, size) -> Math.max(0, size - bytes));
        }
    }

    synchronized String decorate(String report, long elapsedNanos) {
        var total = Saved.NONE;
        for (var saved : completed.values()) total = total.plus(saved);
        var lines = report.split("\n", -1);
        var output = new StringBuilder(lines[0]);
        if (totalBytes >= 0) output.append(", save ").append(size(totalBytes));
        output.append(", ").append(throughput(total, elapsedNanos));
        var labels = new HashMap<String, String>();
        var ambiguous = new HashSet<String>();
        var dimensions = new HashSet<>(dimensionBytes.keySet());
        dimensions.addAll(completed.keySet());
        for (var key : dimensions) {
            labels.put(key, key);
            var path = key.substring(key.indexOf(':') + 1);
            var shortName = path.startsWith("the_") && path.length() > 4 ? path.substring(4) : path;
            if (labels.putIfAbsent(shortName, key) != null) ambiguous.add(shortName);
        }
        ambiguous.forEach(labels::remove);
        for (int index = 1; index < lines.length; index++) {
            String line = lines[index];
            if (line.startsWith("- ")) {
                String row = line.substring(2);
                int layerSeparator = row.indexOf(": ");
                int activitySeparator = row.indexOf(" (");
                int end = layerSeparator >= 0 ? layerSeparator : activitySeparator >= 0 ? activitySeparator : row.length();
                var key = labels.get(row.substring(0, end));
                line += detail(key, elapsedNanos);
            } else if (line.startsWith("Completed ") && line.indexOf(": ") >= 0) {
                int start = line.indexOf(": ");
                var names = line.substring(start + 2).split(", ");
                for (int name = 0; name < names.length; name++) {
                    var key = labels.get(names[name]);
                    names[name] += detail(key, elapsedNanos);
                }
                line = line.substring(0, start + 2) + String.join(", ", names);
            }
            output.append('\n').append(line);
        }
        completed.clear();
        return output.toString();
    }

    private String detail(String key, long elapsedNanos) {
        if (key == null) return "";
        Long bytes = dimensionBytes.get(key);
        Saved saved = completed.get(key);
        String details = bytes == null ? "" : size(bytes);
        if (saved != null) details += (details.isEmpty() ? "" : "; ") + throughput(saved, elapsedNanos);
        return details.isEmpty() ? "" : " [" + details + "]";
    }

    private static String size(long bytes) {
        return bytes >= 1_000_000_000 ? String.format(Locale.ROOT, "%.2f GB", bytes / 1e9)
                : String.format(Locale.ROOT, "%.2f MB", bytes / 1e6);
    }

    private static String throughput(Saved saved, long nanos) {
        double seconds = Math.max(1, nanos) / 1e9;
        return String.format(Locale.ROOT, "recompress %.1f chunks/s, %.2f MB/s freed",
                saved.chunks / seconds, saved.bytes / seconds / 1e6);
    }
}
