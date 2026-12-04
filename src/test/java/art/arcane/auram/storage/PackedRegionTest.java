package art.arcane.auram.storage;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayOutputStream;
import java.io.InterruptedIOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.zip.DeflaterOutputStream;

import static org.junit.Assert.*;

public class PackedRegionTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void convertsAnvilIncludingSparseGroupsAndMatchesTheBaseAfterEdits() throws Exception {
        var input = temp.newFile("r.-1.3.mca").toPath();
        var target = temp.newFile("r.-1.3.auram").toPath();
        var chunks = Map.of(0, new byte[]{1, 2, 3}, 31, new byte[]{4, 5}, 1023, new byte[]{6});
        var anvil = ByteBuffer.allocate(4096 * (2 + chunks.size()));
        int sector = 2;
        for (var entry : chunks.entrySet()) {
            var encoded = new ByteArrayOutputStream();
            try (var deflate = new DeflaterOutputStream(encoded)) {
                deflate.write(entry.getValue());
            }
            anvil.putInt(entry.getKey() * 4, (sector << 8) | 1);
            anvil.position(sector++ * 4096).putInt(encoded.size() + 1).put((byte) 2).put(encoded.toByteArray());
        }
        Files.write(input, anvil.array());
        try (var source = new AnvilChunks(input)) {
            var expected = PackedRegion.build(target, source, 9, () -> false);
            assertEquals(3, expected.chunks());
            try (var packed = new PackedRegion(target, true)) {
                assertEquals(expected, packed.verify(() -> false));
                for (int slot = 0; slot < PackedRegion.SLOTS; slot++) assertArrayEquals(chunks.get(slot), packed.chunk(slot));
                packed.append(0, null, true);
                packed.append(1, new byte[]{8}, true);
                assertTrue(packed.matchesBase(source, () -> false));
                assertFalse(packed.matchesBase(slot -> null, () -> false));
            }
        }
    }

    @Test
    public void reopensUpdatesAndIgnoresInterruptedTail() throws Exception {
        var target = temp.getRoot().toPath().resolve("r.-1.-1.auram");
        int slot = PackedRegion.slot(-1, -1);
        assertEquals(1023, slot);
        try (var packed = PackedRegion.create(target)) {
            packed.append(slot, new byte[]{1}, true);
            packed.append(21, new byte[]{2}, false);
            packed.append(21, null, true);
        }
        Files.write(target, new byte[18], StandardOpenOption.APPEND);
        try (var packed = new PackedRegion(target, true)) {
            assertArrayEquals(new byte[]{1}, packed.chunk(slot));
            assertNull(packed.chunk(21));
            packed.append(slot, new byte[]{3}, true);
        }
        try (var packed = new PackedRegion(target, false)) {
            assertArrayEquals(new byte[]{3}, packed.chunk(slot));
            assertEquals(1, packed.verify(() -> false).chunks());
        }
    }

    @Test
    public void cancelledBuildStopsReadingBeforeTheNextGroup() throws Exception {
        var target = temp.newFile().toPath();
        assertThrows(InterruptedIOException.class, () -> PackedRegion.build(target,
                slot -> { throw new AssertionError("Read after cancellation"); }, 9, () -> true));
    }
}
