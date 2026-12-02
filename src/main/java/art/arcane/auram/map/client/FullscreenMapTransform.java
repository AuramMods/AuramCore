package art.arcane.auram.map.client;

import net.minecraft.world.level.ChunkPos;

/** Converts the fullscreen map's animated terrain position to and from GUI coordinates. */
public record FullscreenMapTransform(double minBlockX, double minBlockZ, double pixelsPerBlock) {
    public static FullscreenMapTransform fromLayout(int regionX, int regionZ, double scrollX, double scrollY,
                                                    int regionSize, double scale) {
        double layoutPixelsPerBlock = regionSize / 512.0;
        return new FullscreenMapTransform(regionX * 512.0 + scrollX / layoutPixelsPerBlock,
                regionZ * 512.0 + scrollY / layoutPixelsPerBlock, layoutPixelsPerBlock * scale);
    }

    public ChunkPos chunkAt(double x, double y) {
        // Invert the same snapped boundaries used to draw the highlight.
        int chunkX = (int) Math.floor((minBlockX + (Math.floor(x) + 0.5) / pixelsPerBlock) / 16);
        int chunkZ = (int) Math.floor((minBlockZ + (Math.floor(y) + 0.5) / pixelsPerBlock) / 16);
        if (x < chunkEdgeX(chunkX)) chunkX--;
        if (y < chunkEdgeY(chunkZ)) chunkZ--;
        return new ChunkPos(chunkX, chunkZ);
    }

    public int chunkEdgeX(int chunkX) {
        return (int) Math.round((chunkX * 16.0 - minBlockX) * pixelsPerBlock);
    }

    public int chunkEdgeY(int chunkZ) {
        return (int) Math.round((chunkZ * 16.0 - minBlockZ) * pixelsPerBlock);
    }
}
