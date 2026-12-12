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
    public void chunkStreamsStayBoundedAcrossGroupChangesAndEdits() throws Exception {
        var target = temp.newFile().toPath();
        var chunks = Map.of(0, new byte[]{1, 2}, 1, new byte[]{3}, 8, new byte[]{4});
        PackedRegion.build(target, chunks::get, 1, () -> false);
        try (var packed = new PackedRegion(target, true)) {
            var initial = packed.chunkStream(0);
            assertEquals(1, initial.read());
            assertArrayEquals(chunks.get(8), packed.chunkStream(8).readAllBytes());
            packed.append(0, new byte[]{9}, false);
            assertArrayEquals(new byte[]{2}, initial.readAllBytes());
            initial.reset();
            assertArrayEquals(chunks.get(0), initial.readAllBytes());
            assertArrayEquals(new byte[]{9}, packed.chunkStream(0).readAllBytes());
            assertArrayEquals(chunks.get(1), packed.chunk(1));
            packed.chunk(1)[0] = 7;
            assertArrayEquals(new byte[]{7}, packed.chunkStream(1).readAllBytes());
            packed.append(0, null, false);
            assertNull(packed.chunkStream(0));
        }
    }

    @Test
    public void chunkStreamValidatesEvenLengthsAfterTheRequestedPayload() throws Exception {
        var target = temp.newFile().toPath();
        var raw = ByteBuffer.allocate(4 * PackedRegion.GROUP_SLOTS + 1);
        raw.putInt(1).put((byte) 7);
        raw.putInt(raw.capacity() - Integer.BYTES, -1);
        byte[] encoded = com.github.luben.zstd.Zstd.compress(raw.array());
        int header = Long.BYTES + 16 * PackedRegion.GROUP_COUNT;
        var file = ByteBuffer.allocate(header + encoded.length);
        file.putLong(0x415552414d524731L).putLong(header).putInt(encoded.length).putInt(raw.capacity());
        file.position(header).put(encoded);
        Files.write(target, file.array());
        try (var packed = new PackedRegion(target, false)) {
            assertThrows(java.io.IOException.class, () -> packed.chunkStream(0));
            assertThrows(java.io.IOException.class, () -> packed.chunk(0));
        }
    }

    @Test
    public void cancelledBuildStopsReadingBeforeTheNextGroup() throws Exception {
        var target = temp.newFile().toPath();
        assertThrows(InterruptedIOException.class, () -> PackedRegion.build(target,
                slot -> { throw new AssertionError("Read after cancellation"); }, 9, () -> true));
    }
}
