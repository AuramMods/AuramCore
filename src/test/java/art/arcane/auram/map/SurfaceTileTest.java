package art.arcane.auram.map;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Random;

import static org.junit.Assert.*;

public class SurfaceTileTest {
    private static final ResourceLocation DIMENSION = new ResourceLocation("test", "surface");

    @Test
    public void negativeChunkCoordinatesKeepTheirTileAndSlot() {
        var key = SurfaceTile.Key.atChunk(DIMENSION, -1, -9);
        assertEquals(-1, key.x());
        assertEquals(-2, key.z());
        assertEquals(63, SurfaceTile.slot(-1, -9));
        assertEquals(new ChunkPos(-1, -9), key.chunkAt(63));
    }

    @Test
    public void partialTileRoundTripsAndOnlyChangesRevisionWhenPixelsChange() throws IOException {
        var tile = new SurfaceTile();
        int[] colors = new int[SurfaceTile.CHUNK_PIXELS];
        Arrays.fill(colors, 0xff1177bb);
        assertTrue(tile.put(0, colors));
        assertTrue(tile.put(63, colors));
        assertFalse(tile.put(63, colors));
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        tile.write(encoded);
        SurfaceTile copy = SurfaceTile.read(new ByteArrayInputStream(encoded.toByteArray()));
        assertEquals(tile.version(), copy.version());
        assertEquals(2, copy.version().revision());
        assertTrue(copy.version().contains(63));
        assertFalse(copy.version().contains(1));
        assertEquals(0xff1177bb, copy.pixel(63, 15, 15));
        assertEquals(0, copy.pixel(1, 0, 0));
    }

    @Test
    public void fullIncompressibleTileFitsPacketAndTruncationFails() throws IOException {
        var tile = new SurfaceTile();
        Random random = new Random(1);
        int[] colors = new int[SurfaceTile.CHUNK_PIXELS];
        for (int slot = 0; slot < 64; slot++) {
            for (int i = 0; i < colors.length; i++) {
                colors[i] = random.nextInt();
            }
            tile.put(slot, colors);
        }
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        tile.write(encoded);
        assertTrue(encoded.size() <= SurfaceTile.MAX_ENCODED_BYTES);
        byte[] truncated = Arrays.copyOf(encoded.toByteArray(), encoded.size() - 17);
        assertThrows(IOException.class, () -> SurfaceTile.read(new ByteArrayInputStream(truncated)));
    }

    @Test
    public void preservesLegacyPixelsAndStreamsDetailOnlyToSupportedClients() throws IOException {
        var tile = new SurfaceTile();
        var columns = new SurfaceColumns();
        var sand = new ResourceLocation("atum", "sand");
        var oasis = new ResourceLocation("atum", "oasis");
        int[] pixels = new int[SurfaceTile.CHUNK_PIXELS];
        Arrays.fill(pixels, 0xff804020);
        for (int i = 0; i < pixels.length; i++) columns.set(i, -17, i == 255, sand, oasis);
        assertTrue(tile.put(0, pixels));
        assertTrue(tile.put(63, pixels));
        assertTrue(tile.putColumns(63, columns));
        assertFalse(tile.putColumns(63, columns));

        var detailed = new ByteArrayOutputStream();
        tile.write(detailed);
        var copy = SurfaceTile.read(new ByteArrayInputStream(detailed.toByteArray()));
        assertEquals(tile.version(), copy.version());
        assertEquals(Long.MIN_VALUE, copy.version().detailed());
        assertNull(copy.columns(0));
        assertEquals(-17, copy.columns(63).height(255));
        assertTrue(copy.columns(63).water(255));
        assertEquals(sand, copy.columns(63).block(255));
        assertEquals(oasis, copy.columns(63).biome(255));

        var legacy = new ByteArrayOutputStream();
        tile.write(legacy, false);
        var preview = SurfaceTile.read(new ByteArrayInputStream(legacy.toByteArray()));
        assertEquals(tile.version().streamRevision(false), preview.version().revision());
        assertNotEquals(tile.version().streamRevision(true), preview.version().revision());
        assertEquals(0, preview.version().detailed());
        assertEquals(copy.pixel(63, 15, 15), preview.pixel(63, 15, 15));
    }
}
