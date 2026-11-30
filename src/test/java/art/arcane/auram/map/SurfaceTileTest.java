package art.arcane.auram.map;

import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Random;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

import static org.junit.Assert.*;

public class SurfaceTileTest {
    private static final ResourceLocation SAND = new ResourceLocation("atum", "sand");
    private static final ResourceLocation OASIS = new ResourceLocation("atum", "oasis");

    @Test
    public void roundTripsCoverageAcrossNegativeTileBoundaries() throws IOException {
        var key = SurfaceTile.Key.atChunk(new ResourceLocation("minecraft", "overworld"), -1, -1);
        assertEquals(-1, key.x());
        assertEquals(-1, key.z());
        assertEquals(63, SurfaceTile.slot(-1, -1));
        assertEquals(-1, key.chunkAt(63).x);
        assertEquals(-1, key.chunkAt(63).z);

        var tile = new SurfaceTile();
        assertTrue(tile.putColumns(0, columns()));
        assertTrue(tile.putColumns(63, columns()));
        assertFalse(tile.putColumns(63, columns()));
        byte[] encoded = encode(tile);
        var copy = SurfaceTile.readNetwork(encoded);
        assertEquals(tile.version(), copy.version());
        assertEquals(2, copy.version().revision());
        assertTrue(copy.contains(63));
        assertFalse(copy.contains(1));
        assertTrue(copy.columns(63).sameAs(columns()));
        assertSame(encoded, SurfaceTile.forNetwork(encoded));
    }

    @Test
    public void migratesOldDetailedTilesWithoutShippingAnyOfTheirPreviewPixels() throws IOException {
        byte[] legacy = oldTile(true);
        assertThrows(IOException.class, () -> SurfaceTile.readNetwork(legacy));
        var archive = SurfaceTile.read(new ByteArrayInputStream(legacy));
        assertEquals(1 | Long.MIN_VALUE, archive.version().coverage());
        assertEquals(Long.MIN_VALUE, archive.version().detailed());
        assertFalse(archive.contains(0));

        byte[] migrated = SurfaceTile.forNetwork(legacy);
        var imported = SurfaceTile.readNetwork(migrated);
        assertEquals(archive.version(), imported.version());
        assertEquals(-17, imported.columns(63).height(255));
        assertTrue(imported.columns(63).water(255));
        assertEquals(SAND, imported.columns(63).block(255));
        assertEquals(OASIS, imported.columns(63).biome(255));

        try (var payload = new InflaterInputStream(new ByteArrayInputStream(migrated, 28, migrated.length - 28))) {
            var expected = new ByteArrayOutputStream();
            columns().write(new DataOutputStream(expected));
            assertArrayEquals(expected.toByteArray(), payload.readAllBytes());
        }
    }

    @Test
    public void previewOnlyFilesAreBackfillHintsButNeverNetworkTiles() throws IOException {
        byte[] legacy = oldTile(false);
        var archive = SurfaceTile.read(new ByteArrayInputStream(legacy));
        assertEquals(1 | Long.MIN_VALUE, archive.version().coverage());
        assertEquals(0, archive.version().detailed());
        assertFalse(archive.contains(0));
        assertArrayEquals(new byte[0], SurfaceTile.forNetwork(legacy));
        assertThrows(IOException.class, () -> SurfaceTile.readNetwork(legacy));
        assertTrue(archive.putColumns(0, columns()));
        assertEquals(1, SurfaceTile.readNetwork(encode(archive)).version().detailed());
    }

    @Test
    public void fullDetailedTileFitsPacketAndTruncationFails() throws IOException {
        var tile = new SurfaceTile();
        var random = new Random(1);
        for (int slot = 0; slot < 64; slot++) {
            var columns = new SurfaceColumns();
            for (int i = 0; i < SurfaceTile.CHUNK_PIXELS; i++) {
                columns.set(i, random.nextInt(4096) - 2048, random.nextBoolean(),
                        new ResourceLocation("test", "block" + random.nextInt(1000)), OASIS);
            }
            tile.putColumns(slot, columns);
        }
        byte[] encoded = encode(tile);
        assertTrue(encoded.length <= SurfaceTile.MAX_ENCODED_BYTES);
        byte[] truncated = Arrays.copyOf(encoded, encoded.length - 17);
        assertThrows(IOException.class, () -> SurfaceTile.readNetwork(truncated));
    }

    private static SurfaceColumns columns() {
        var columns = new SurfaceColumns();
        for (int i = 0; i < SurfaceTile.CHUNK_PIXELS; i++) columns.set(i, -17, i == 255, SAND, OASIS);
        return columns;
    }

    private static byte[] encode(SurfaceTile tile) throws IOException {
        var output = new ByteArrayOutputStream();
        tile.write(output);
        return output.toByteArray();
    }

    private static byte[] oldTile(boolean withColumns) throws IOException {
        var output = new ByteArrayOutputStream();
        var header = new DataOutputStream(output);
        header.writeInt(withColumns ? 0x41534d02 : 0x41534d01);
        header.writeLong(7);
        header.writeLong(1 | Long.MIN_VALUE);
        if (withColumns) header.writeLong(Long.MIN_VALUE);
        try (var data = new DataOutputStream(new DeflaterOutputStream(output))) {
            for (int i = 0; i < 2 * SurfaceTile.CHUNK_PIXELS; i++) data.writeInt(0xff804020);
            if (withColumns) {
                data.writeShort(2);
                data.writeUTF(SAND.toString());
                data.writeUTF(OASIS.toString());
                for (int i = 0; i < SurfaceTile.CHUNK_PIXELS; i++) {
                    data.writeShort((-17 & 0x7fff) | (i == 255 ? 0x8000 : 0));
                    data.writeShort(0);
                    data.writeShort(1);
                }
            }
        }
        return output.toByteArray();
    }
}
