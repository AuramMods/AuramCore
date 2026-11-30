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

    private static final ResourceLocation STONE = new ResourceLocation("minecraft", "stone");
    private static final ResourceLocation PLAINS = new ResourceLocation("minecraft", "plains");

    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void samplesTerrainAtEachLevelAndPreservesUnknownChunks() {
        var source = new SurfaceTile();
        source.putColumns(63, columns(75));
        for (int level = 1; level <= SurfaceOverview.MAX_LEVEL; level++) {
            var key = new SurfaceOverview.Key(DIMENSION, level, -1, -1);
            assertEquals(-key.span(), key.minX());
            int count = SurfaceOverview.SIZE * SurfaceOverview.SIZE;
            var sampled = new SurfaceColumns(count);
            SurfaceOverview.sample(sampled, key, key.span() - 1, key.span() - 1, source);
            int filledSide = 16 / key.span();
            assertEquals(filledSide * filledSide, java.util.stream.IntStream.range(0, count).filter(sampled::has).count());
            assertEquals(75 + 16 - key.span() / 2, sampled.height(count - 1));
            assertEquals(STONE, sampled.block(count - 1));
            assertFalse(sampled.has(0));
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
        tile.putColumns(0, columns(100));
        Path raw = write(root, source, tile);
        var versions = new HashMap<SurfaceTile.Key, SurfaceTile.Version>();
        versions.put(source, tile.version());

        var firstCache = new SurfaceOverviewCache(root);
        var local = firstCache.local(key, false);
        byte[] encoded = firstCache.server(key, versions::get, 0);
        var server = SurfaceOverviewCache.decode(encoded);
        assertEquals(local.revision(), server.revision());
        assertTrue(local.columns().sameAs(server.columns()));
        assertTrue(encoded.length < Files.size(raw) * 4);
        assertEquals(0, firstCache.server(key, versions::get, local.revision()).length);
        Files.delete(raw);

        var reopened = new SurfaceOverviewCache(root);
        assertTrue(local.columns().sameAs(reopened.local(key, false).columns()));
        assertArrayEquals(encoded, reopened.server(key, versions::get, 0));

        tile.putColumns(0, columns(45));
        write(root, source, tile);
        versions.put(source, tile.version());
        var refreshed = SurfaceOverviewCache.decode(reopened.server(key, versions::get, local.revision()));
        assertNotEquals(local.revision(), refreshed.revision());
        assertEquals(49, refreshed.columns().height(0));
        assertFalse(refreshed.columns().has(SurfaceOverview.SIZE - 1));
        assertThrows(IOException.class, () -> SurfaceOverviewCache.decode(Arrays.copyOf(encoded, 20)));
    }

    private static SurfaceColumns columns(int height) {
        var columns = new SurfaceColumns();
        for (int i = 0; i < SurfaceTile.CHUNK_PIXELS; i++) columns.set(i, height + i % 16, true, STONE, PLAINS);
        return columns;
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
