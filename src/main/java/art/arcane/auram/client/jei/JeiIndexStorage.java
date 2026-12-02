package art.arcane.auram.client.jei;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.UUID;
import java.util.zip.GZIPInputStream;

/** A small index is a regular gzip. Larger indexes publish immutable parts before their manifest. */
final class JeiIndexStorage {
    static final int PART_BYTES = 10 * 1024 * 1024;
    private static final int MANIFEST_MAGIC = 0x4a495031; // JIP1, distinct from the gzip header

    private JeiIndexStorage() {}

    static synchronized DataInputStream open(Path target) throws IOException {
        if (Files.size(target) > PART_BYTES) {
            // Older versions wrote an unbounded gzip. A read-only installation can still use it.
            try {
                publish(target, target);
            } catch (IOException ignored) {
                // Fall through to the original gzip if migration was unsuccessful.
            }
        }

        var primary = new DataInputStream(new BufferedInputStream(Files.newInputStream(target)));
        InputStream compressed = primary;
        try {
            primary.mark(4);
            if (primary.readInt() == MANIFEST_MAGIC) {
                Manifest manifest = Manifest.read(primary);
                primary.close();
                compressed = manifest.openParts(target);
            } else {
                primary.reset();
            }
            return new DataInputStream(new GZIPInputStream(compressed));
        } catch (IOException | RuntimeException failure) {
            try {
                compressed.close();
            } catch (IOException closeError) {
                failure.addSuppressed(closeError);
            }
            throw failure;
        }
    }

    static synchronized void publish(Path target, Path gzip) throws IOException {
        long length = Files.size(gzip);
        if (target.equals(gzip) && length <= PART_BYTES) return;
        Manifest previous = previousManifest(target);
        Manifest next = null;
        Path staged = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
        try {
            if (length <= PART_BYTES) {
                Files.copy(gzip, staged, StandardCopyOption.REPLACE_EXISTING);
            } else {
                next = new Manifest(UUID.randomUUID(), length);
                Files.createDirectory(next.directory(target));
                next.writeParts(target, gzip);
                try (var output = new DataOutputStream(Files.newOutputStream(staged))) {
                    output.writeInt(MANIFEST_MAGIC);
                    output.writeLong(next.id.getMostSignificantBits());
                    output.writeLong(next.id.getLeastSignificantBits());
                    output.writeLong(length);
                }
            }
            try {
                Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(staged, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException failure) {
            if (next != null) next.removeParts(target);
            throw failure;
        } finally {
            Files.deleteIfExists(staged);
        }
        if (previous != null) previous.removeParts(target);
    }

    private static Manifest previousManifest(Path target) {
        // The old pointer is only needed for cleanup. Even a broken cache can be replaced.
        try (var input = new DataInputStream(Files.newInputStream(target))) {
            return input.readInt() == MANIFEST_MAGIC ? Manifest.read(input) : null;
        } catch (IOException ignored) {
            return null;
        }
    }

    private record Manifest(UUID id, long length) {
        static Manifest read(DataInputStream input) throws IOException {
            var manifest = new Manifest(new UUID(input.readLong(), input.readLong()), input.readLong());
            if (manifest.length <= PART_BYTES || input.read() != -1) throw new IOException("Invalid JEI index manifest");
            return manifest;
        }

        Path directory(Path target) {
            return target.resolveSibling(target.getFileName() + ".parts-" + id);
        }

        void writeParts(Path target, Path gzip) throws IOException {
            Path directory = directory(target);
            try (InputStream source = Files.newInputStream(gzip)) {
                byte[] buffer = new byte[PART_BYTES];
                long remaining = length;
                for (int i = 0; remaining > 0; i++) {
                    int count = (int) Math.min(remaining, PART_BYTES);
                    if (source.readNBytes(buffer, 0, count) != count) throw new IOException("Truncated JEI index");
                    try (var part = Files.newOutputStream(directory.resolve(i + ".part"))) {
                        part.write(buffer, 0, count);
                    }
                    remaining -= count;
                }
                if (source.read() != -1) throw new IOException("JEI index changed during split");
            }
        }

        InputStream openParts(Path target) throws IOException {
            // Acquire all handles before releasing the publication lock, including parts a reader needs later.
            Path directory = directory(target);
            var parts = new ArrayList<InputStream>();
            try {
                long remaining = length;
                for (int i = 0; remaining > 0; i++) {
                    Path part = directory.resolve(i + ".part");
                    long expected = Math.min(remaining, PART_BYTES);
                    if (Files.size(part) != expected) throw new IOException("Incorrect JEI index part size: " + part);
                    parts.add(Files.newInputStream(part));
                    remaining -= expected;
                }
                return new BufferedInputStream(new SequenceInputStream(Collections.enumeration(parts)));
            } catch (IOException | RuntimeException failure) {
                for (InputStream part : parts) {
                    try {
                        part.close();
                    } catch (IOException closeError) {
                        failure.addSuppressed(closeError);
                    }
                }
                throw failure;
            }
        }

        void removeParts(Path target) {
            Path directory = directory(target);
            try {
                try (var parts = Files.newDirectoryStream(directory, "*.part")) {
                    for (Path part : parts) Files.deleteIfExists(part);
                }
                Files.deleteIfExists(directory);
            } catch (IOException ignored) {
                // Already open readers can delay deletion on some file systems.
            }
        }
    }
}
