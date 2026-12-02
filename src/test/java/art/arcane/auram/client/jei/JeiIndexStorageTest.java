package art.arcane.auram.client.jei;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.List;
import java.util.Random;
import java.util.zip.GZIPOutputStream;

import static org.junit.Assert.*;

public class JeiIndexStorageTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void exactLimitStaysOneGzipAndFirstExtraByteIsSplit() throws Exception {
        Path target = temp.newFolder().toPath().resolve("index.gz");
        Path gzip = temp.newFile().toPath();
        try (var output = new GZIPOutputStream(Files.newOutputStream(gzip))) {
            output.write(42);
        }
        // Trailing zero padding keeps this a readable gzip at an exact compressed length.
        try (var padded = new RandomAccessFile(gzip.toFile(), "rw")) {
            padded.setLength(JeiIndexStorage.PART_BYTES);
            JeiIndexStorage.publish(target, gzip);
            assertEquals(-1L, Files.mismatch(gzip, target));
            padded.setLength(JeiIndexStorage.PART_BYTES + 1L);
            JeiIndexStorage.publish(target, gzip);
        }
        Path dir = parts(target);
        assertEquals(JeiIndexStorage.PART_BYTES, Files.size(dir.resolve("0.part")));
        assertEquals(1, Files.size(dir.resolve("1.part")));
        try (var decoded = JeiIndexStorage.open(target)) {
            assertEquals(42, decoded.read());
        }
        Files.write(dir.resolve("1.part"), new byte[0]);
        assertThrows(IOException.class, () -> JeiIndexStorage.open(target));
        Files.delete(dir.resolve("1.part"));
        assertThrows(IOException.class, () -> JeiIndexStorage.open(target));
        try (var output = new GZIPOutputStream(Files.newOutputStream(gzip))) {
            output.write(7);
        }
        JeiIndexStorage.publish(target, gzip);
        assertFalse(Files.exists(dir));
        assertEquals(-1L, Files.mismatch(gzip, target));
    }

    @Test
    public void legacyOver100MiBRoundTripsAcrossReplacement() throws Exception {
        Path target = temp.newFolder().toPath().resolve("index.gz");
        MessageDigest expected = MessageDigest.getInstance("SHA-256");
        try (var gzip = new GZIPOutputStream(Files.newOutputStream(target), 65536);
             var data = new DigestOutputStream(gzip, expected)) {
            var random = new Random(42);
            byte[] block = new byte[1024 * 1024];
            for (int i = 0; i < 101; i++) {
                random.nextBytes(block);
                data.write(block);
            }
        }
        assertTrue(Files.size(target) > 100L * 1024 * 1024);
        try (var reader = JeiIndexStorage.open(target)) {
            assertTrue(Files.size(target) < 1024);
            Path directory = parts(target);
            try (var stream = Files.list(directory)) {
                List<Path> files = stream.toList();
                assertEquals(11, files.size());
                for (Path part : files) assertTrue(Files.size(part) <= JeiIndexStorage.PART_BYTES);
            }
            // A reader may still be streaming the previous generation when a replacement is published.
            Path replacement = temp.newFile().toPath();
            try (var output = new GZIPOutputStream(Files.newOutputStream(replacement))) {
                output.write(123);
            }
            JeiIndexStorage.publish(target, replacement);
            var actual = MessageDigest.getInstance("SHA-256");
            assertEquals(101L * 1024 * 1024, reader.transferTo(new DigestOutputStream(OutputStream.nullOutputStream(), actual)));
            assertArrayEquals(expected.digest(), actual.digest());
        }
        try (var current = JeiIndexStorage.open(target)) {
            assertEquals(123, current.read());
        }
    }

    private static Path parts(Path target) throws IOException {
        try (var entries = Files.list(target.getParent())) {
            return entries.filter(Files::isDirectory).findFirst().orElseThrow();
        }
    }
}
