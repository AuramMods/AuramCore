package art.arcane.auram.map;

import net.minecraft.resources.ResourceLocation;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;

import static org.junit.Assert.*;

public class SurfaceOverviewTest {
    private static final ResourceLocation DIMENSION = ResourceLocation.fromNamespaceAndPath("test", "surface");

    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void averagesAtEachLevelAndPreservesUnknownChunks() {
        int[] colors = new int[SurfaceTile.CHUNK_PIXELS];
        for (int i = 0; i < colors.length; i++) colors[i] = (i % 2 == 0) ? 0xff204060 : 0xff406080;
        var source = new SurfaceTile();
        source.put(63, colors);
        for (int level = 1; level <= SurfaceOverview.MAX_LEVEL; level++) {
            var key = new SurfaceOverview.Key(DIMENSION, level, -1, -1);
            assertEquals(-key.span(), key.minX());
            int[] pixels = new int[SurfaceOverview.SIZE * SurfaceOverview.SIZE];
            SurfaceOverview.paint(pixels, key, key.span() - 1, key.span() - 1, source);
            int filledSide = 16 / key.span();
            assertEquals(filledSide * filledSide, Arrays.stream(pixels).filter(color -> color != 0).count());
            assertEquals(0xff305070, pixels[pixels.length - 1]);
            assertEquals(0, pixels[0]);
        }
    }

    @Test
    public void viewportCrossesTheOriginWithoutLosingNegativeTiles() {
        var view = new SurfaceMapView(DIMENSION, 0, 0, -9, -8, 8, 7);
        var keys = SurfaceOverview.keys(view, 3);
        assertEquals(8, keys.size());
        assertTrue(keys.stream().allMatch(key -> key.valid() && key.intersects(view)));
        assertTrue(keys.contains(new SurfaceOverview.Key(DIMENSION, 3, -2, -1)));
        assertFalse(new SurfaceOverview.Key(DIMENSION, 3, 2, 0).intersects(view));
        assertFalse(new SurfaceOverview.Key(DIMENSION, 0, 0, 0).valid());
        assertFalse(new SurfaceOverview.Key(DIMENSION, 3, Integer.MAX_VALUE, 0).valid());
        assertEquals(1, SurfaceOverview.level(0.5));
        assertEquals(2, SurfaceOverview.level(0.25));
        assertEquals(3, SurfaceOverview.level(0.125));
    }

    @Test
    public void reopensFromDiskAndSkipsMatchingRevisions() throws IOException {
        Path root = temp.newFolder("surface").toPath();
        var key = new SurfaceOverview.Key(DIMENSION, 3, -1, 0);
        var source = key.source(0, 0);
        SurfaceTile tile = new SurfaceTile();
        int[] pixels = new int[SurfaceTile.CHUNK_PIXELS];
        Arrays.fill(pixels, 0xff507090);
        tile.put(0, pixels);
        Path raw = write(root, source, tile);
        var versions = new HashMap<SurfaceTile.Key, SurfaceTile.Version>();
        versions.put(source, tile.version());

        var firstCache = new SurfaceOverviewCache(root);
        var local = firstCache.local(key, false);
        byte[] encoded = firstCache.server(key, versions::get, 0);
        var server = SurfaceOverviewCache.decode(encoded);
        assertEquals(local.revision(), server.revision());
        assertArrayEquals(local.pixels(), server.pixels());
        assertTrue(encoded.length < Files.size(raw) * 4);
        assertEquals(0, firstCache.server(key, versions::get, local.revision()).length);
        Files.delete(raw);

        var reopened = new SurfaceOverviewCache(root);
        assertArrayEquals(local.pixels(), reopened.local(key, false).pixels());
        assertArrayEquals(encoded, reopened.server(key, versions::get, 0));

        Arrays.fill(pixels, 0xff2050a0);
        tile.put(0, pixels);
        write(root, source, tile);
        versions.put(source, tile.version());
        var refreshed = SurfaceOverviewCache.decode(reopened.server(key, versions::get, local.revision()));
        assertNotEquals(local.revision(), refreshed.revision());
        assertEquals(0xff2050a0, refreshed.pixels()[0]);
        assertThrows(IOException.class, () -> SurfaceOverviewCache.decode(Arrays.copyOf(encoded, 20)));
    }

    private static Path write(Path root, SurfaceTile.Key key, SurfaceTile tile) throws IOException {
        Path path = root.resolve("test~surface").resolve(key.x() + "." + key.z() + ".amt");
        Files.createDirectories(path.getParent());
        try (var out = Files.newOutputStream(path)) {
            tile.write(out);
        }
        return path;
    }
}
