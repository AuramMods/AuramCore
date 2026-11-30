package art.arcane.auram.client.launch;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Pattern;

final class LaunchLog {
    static final String PROGRESS_LOGGER = "Auram Launch Progress";
    private static final Pattern HEADER = Pattern.compile("^\\[([^]]+)] \\[([^]]+)] \\[([^]]*)]: (.+)$");
    private static final Pattern DURATION = Pattern.compile("(?<![\\w.])\\d+(?:\\.\\d+)?\\s*(?:ms|s|seconds?|milliseconds?)\\b");
    private static final Pattern LOADER_INDEX = Pattern.compile("(?<=\\.jar)%\\d+");
    private static final Pattern UUID = Pattern.compile("\\b[\\da-fA-F]{8}(?:-[\\da-fA-F]{4}){3}-[\\da-fA-F]{12}\\b");
    private static final DateTimeFormatter LOG_TIME =
            DateTimeFormatter.ofPattern("ddMMMyyyy HH:mm:ss.SSS", Locale.ENGLISH);
    private static final int MAX_LINE_BYTES = 64 * 1024;

    private final Path path;
    private final ZoneId zone;
    private final long processStarted;
    private final ByteBuffer buffer = ByteBuffer.allocate(32 * 1024);
    private final ByteArrayOutputStream line = new ByteArrayOutputStream(512);
    private long offset;
    private boolean oversized;

    record Entry(long timestamp, long hash) {}

    LaunchLog(Path path, ZoneId zone, long processStarted) {
        this.path = path;
        this.zone = zone;
        this.processStarted = processStarted;
    }

    void readNew(Consumer<Entry> observe) throws IOException {
        try (var file = FileChannel.open(path)) {
            long length = file.size();
            if (length < offset) {
                offset = 0;
                line.reset();
                oversized = false;
            }
            file.position(offset);
            while (offset < length) {
                buffer.clear().limit((int) Math.min(buffer.capacity(), length - offset));
                int read = file.read(buffer);
                if (read <= 0) break;
                offset += read;
                for (int i = 0; i < read; i++) {
                    byte value = buffer.get(i);
                    if (value == '\n') {
                        if (!oversized) {
                            var entry = parse(line.toString(StandardCharsets.UTF_8).stripTrailing(), zone);
                            if (entry != null && entry.timestamp >= processStarted) observe.accept(entry);
                        }
                        line.reset();
                        oversized = false;
                    } else if (line.size() < MAX_LINE_BYTES) {
                        line.write(value);
                    } else {
                        oversized = true;
                    }
                }
            }
        }
    }

    static Entry parse(String line, ZoneId zone) {
        var header = HEADER.matcher(line);
        if (!header.matches()) return null;
        String logger = header.group(3);
        if (logger.equals(PROGRESS_LOGGER) || logger.startsWith(PROGRESS_LOGGER + "/")) return null;
        try {
            long timestamp = LocalDateTime.parse(header.group(1), LOG_TIME).atZone(zone).toInstant().toEpochMilli();
            String message = header.group(4);
            // The launcher arguments can include account credentials and change every run.
            if (message.startsWith("ModLauncher running: args")) message = "ModLauncher running";
            message = LOADER_INDEX.matcher(message).replaceAll("%#");
            message = UUID.matcher(message).replaceAll("#");
            message = DURATION.matcher(message).replaceAll("#");
            return new Entry(timestamp, hash(logger, message));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static long hash(String logger, String message) {
        long value = 0xcbf29ce484222325L;
        String key = logger + '\n' + message;
        for (int i = 0; i < key.length(); i++) {
            value = (value ^ key.charAt(i)) * 0x100000001b3L;
        }
        return value;
    }
}
