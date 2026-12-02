package art.arcane.auram.map.client;

import org.junit.Test;

import java.util.BitSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MapChunkFadeTest {
    @Test
    public void olderChunksKeepTheirOpacityAsLaterChunksArrive() {
        var fade = new MapChunkFade();
        long start = 100;
        var leftOnly = MapChunkFade.Coverage.scan(2, (x, z) -> x < 16 ? -1 : 0);
        fade.update(-2, -2, 2, leftOnly, start);
        var all = MapChunkFade.Coverage.scan(2, (x, z) -> -1);
        long later = start + MapChunkFade.DURATION;
        fade.update(-2, -2, 2, all, later);

        assertTrue(fade.covers(-2, -2, -1, 0, later));
        assertEquals(0L, fade.age(1, 0, later));
        assertFalse(fade.covers(-2, -2, 0, 0, later + MapChunkFade.DURATION - 1));
        assertTrue(fade.covers(-2, -2, 0, 0, later + MapChunkFade.DURATION));
    }

    @Test
    public void aSingleUncoveredPixelKeepsTheCoarseTileVisible() {
        var fade = new MapChunkFade();
        var coverage = MapChunkFade.Coverage.scan(2, (x, z) -> x == 4 && z == 8 ? 0 : -1);
        fade.update(0, 0, 2, coverage, 100);

        assertFalse(fade.covers(0, 0, 2, 2, 100 + MapChunkFade.DURATION));
        assertTrue(fade.covers(1, 0, 2, 2, 100 + MapChunkFade.DURATION));
    }

    @Test
    public void knownAirCountsAsCoverageAfterTheFade() {
        var fade = new MapChunkFade();
        var air = new BitSet();
        for (int row = 0; row < 16; row++) air.set(row * 32, row * 32 + 16);
        var coverage = MapChunkFade.Coverage.scan(2, (x, z) -> 0, air);
        long start = 100;
        fade.update(0, 0, 2, coverage, start);

        assertFalse(fade.covers(0, 0, 1, 1, start));
        long settled = start + MapChunkFade.DURATION;
        assertTrue(fade.covers(0, 0, 1, 1, settled));
        assertFalse(fade.covers(1, 0, 2, 1, settled));
    }

    @Test
    public void crossingTheOriginPreservesTheOverlappingMinimapChunks() {
        var fade = new MapChunkFade();
        var coverage = MapChunkFade.Coverage.scan(2, (x, z) -> -1);
        fade.update(-1, -1, 2, coverage, 100);
        long later = 100 + MapChunkFade.DURATION;
        fade.update(0, 0, 2, coverage, later);

        assertTrue(fade.covers(0, 0, 1, 1, later));
        assertFalse(fade.covers(0, 0, 2, 2, later));
        assertEquals(0L, fade.age(1, 1, later));
    }
}
