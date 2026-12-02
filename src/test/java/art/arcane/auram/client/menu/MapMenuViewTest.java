package art.arcane.auram.client.menu;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MapMenuViewTest {
    @Test
    public void usesSixteenChunksWhenCovered() {
        int zoom = MapMenuView.widestCoveredZoom(960, ignored -> true);
        assertEquals(128.0, MapMenuView.halfSpan(960, zoom), 0.0);
        assertEquals(72.0, MapMenuView.halfSpan(540, zoom), 0.0);
    }

    @Test
    public void usesRecordedVoidForTheAetherAndEnd() {
        var aether = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("aether:the_aether"));
        assertTrue(MapMenuView.countsRecordedVoid(aether));
        assertTrue(MapMenuView.countsRecordedVoid(Level.END));
        assertFalse(MapMenuView.countsRecordedVoid(Level.OVERWORLD));
        assertFalse(MapMenuView.countsRecordedVoid(Level.NETHER));
    }

    @Test
    public void fitsRecordedChunksAcrossANegativeRegionBoundary() {
        int zoom = MapMenuView.widestCoveredZoom(960, candidate -> MapMenuView.covers(
                -512, -16, MapMenuView.halfSpan(960, candidate), MapMenuView.halfSpan(540, candidate),
                (x, z) -> x >= -40 && x <= -25 && z >= -6 && z <= 3));
        assertEquals(960, zoom);
    }

    @Test
    public void stillZoomsInWhenAnEdgeChunkIsUnrecorded() {
        int zoom = MapMenuView.widestCoveredZoom(960, candidate -> MapMenuView.covers(
                -512, -16, MapMenuView.halfSpan(960, candidate), MapMenuView.halfSpan(540, candidate),
                (x, z) -> x != -40 || z != -1));
        assertEquals(1098, zoom);
    }

    @Test
    public void stopsAtTheFirstZoomWithCompleteCoverage() {
        int zoom = MapMenuView.widestCoveredZoom(960, candidate -> candidate >= 2017);
        assertEquals(2017, zoom);
    }

    @Test
    public void leavesNoViewWhenEvenTheTightestFrameIsMissingTiles() {
        assertEquals(0, MapMenuView.widestCoveredZoom(960, ignored -> false));
    }
}
