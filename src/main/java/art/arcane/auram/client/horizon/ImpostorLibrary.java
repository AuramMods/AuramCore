package art.arcane.auram.client.horizon;

import com.mojang.logging.LogUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

public final class ImpostorLibrary {
    private ImpostorLibrary() {}

    public static String bakeProfile(String fingerprint) {
        return fingerprint.lines().filter(line -> !line.startsWith("mod ") && !line.startsWith("pack "))
                .collect(Collectors.joining("\n", "", "\n"));
    }

    public static void importLegacy(Path current, String profile) {
        Path legacyRoot = current.getParent().resolveSibling("impostors");
        if (!Files.isDirectory(legacyRoot)) return;
        try (var folders = Files.list(legacyRoot)) {
            // The stable library always wins. Prefer recent legacy pictures for any missing appearance.
            var legacy = folders.filter(p -> p.getFileName().toString().matches("[0-9a-f]{16}"))
                    .sorted(Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed()).toList();
            for (Path source : legacy) {
                Path marker = current.resolve(".imported-" + source.getFileName());
                Path fingerprint = source.resolve("fingerprint.txt");
                if (Files.exists(marker) || !Files.isRegularFile(fingerprint)) continue;
                String text = Files.readString(fingerprint);
                if (text.equals(profile) || !profile.equals(bakeProfile(text))) continue;
                importFolder(source, current);
                // Regenerate in Living Horizon can clear the sheets without resurrecting them from old folders.
                Files.writeString(marker, "");
            }
        } catch (IOException | java.io.UncheckedIOException e) {
            LogUtils.getLogger().warn("Could not finish importing saved Living Horizon pictures into {}", current, e);
        }
    }

    private static void importFolder(Path source, Path current) throws IOException {
        try (var files = Files.walk(source, 2)) {
            for (Path file : files.filter(p -> p.getFileName().toString().endsWith(".bin")).toList()) {
                Path relative = source.relativize(file);
                if (relative.getNameCount() != 2 || !Files.isRegularFile(file)) continue;
                Path target = current.resolve(relative);
                if (Files.exists(target)) continue;
                Files.createDirectories(target.getParent());
                Path temp = Files.createTempFile(target.getParent(), ".import-", ".part");
                try {
                    Files.copy(file, temp, StandardCopyOption.REPLACE_EXISTING);
                    Files.move(temp, target);
                } finally {
                    Files.deleteIfExists(temp);
                }
            }
        }
        Path oldMasks = source.resolve("restless.txt");
        if (!Files.exists(oldMasks)) return;
        Path masks = current.resolve("restless.txt");
        Map<String, Long> merged = new TreeMap<>();
        if (Files.exists(masks)) readMasks(masks, merged);
        readMasks(oldMasks, merged);
        var lines = merged.entrySet().stream().map(e -> e.getKey() + " " + Long.toHexString(e.getValue())).toList();
        Path temp = Files.createTempFile(current, ".restless-", ".part");
        try {
            Files.write(temp, lines);
            Files.move(temp, masks, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void readMasks(Path file, Map<String, Long> masks) throws IOException {
        for (String line : Files.readAllLines(file)) {
            String[] fields = line.trim().split(" +");
            if (fields.length != 3) continue;
            try {
                String key = fields[0] + " " + Integer.parseInt(fields[1]);
                masks.merge(key, Long.parseUnsignedLong(fields[2], 16), (a, b) -> a | b);
            } catch (NumberFormatException ignored) {
                // Keep any other valid learnt flags in the same file.
            }
        }
    }
}
