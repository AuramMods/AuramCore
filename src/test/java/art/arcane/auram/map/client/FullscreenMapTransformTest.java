package art.arcane.auram.map.client;

import net.minecraft.world.level.ChunkPos;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class FullscreenMapTransformTest {
    @Test
    public void pickAndDrawUseTheSameEdgesAcrossZoomAndPan() {
        for (double zoom : new double[] {0.0625, 0.4375, 1.0, 2.75, 4.0}) {
            int layout = (int) (zoom * 512);
            var view = FullscreenMapTransform.fromLayout(-2, -3, 1007.25 * zoom, 1543.375 * zoom,
                    layout, 1.003125);
            for (int chunkX = -3; chunkX <= 3; chunkX++) {
                for (int chunkZ = -3; chunkZ <= 3; chunkZ++) {
                    var expected = new ChunkPos(chunkX, chunkZ);
                    int left = view.chunkEdgeX(chunkX);
                    int top = view.chunkEdgeY(chunkZ);
                    int right = view.chunkEdgeX(chunkX + 1);
                    int bottom = view.chunkEdgeY(chunkZ + 1);
                    assertEquals(expected, view.chunkAt(left, top));
                    assertEquals(expected, view.chunkAt(right - 0.1, bottom - 0.1));
                    assertEquals(new ChunkPos(chunkX + 1, chunkZ + 1), view.chunkAt(right, bottom));
                }
            }
        }
    }

    @Test
    public void sharedEdgesStayAlignedOnHalfPixels() {
        var view = new FullscreenMapTransform(-0.5, 15.5, 1);
        assertEquals(1, view.chunkEdgeX(0));
        assertEquals(1, view.chunkEdgeY(1));
        assertEquals(new ChunkPos(-1, 0), view.chunkAt(0, 0));
        assertEquals(new ChunkPos(0, 1), view.chunkAt(1, 1));
    }
}
