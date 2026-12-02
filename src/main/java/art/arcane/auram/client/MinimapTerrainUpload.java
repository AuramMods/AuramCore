package art.arcane.auram.client;

import art.arcane.auram.map.client.MapChunkFade;
import art.arcane.auram.map.client.MapChunkFadeTexture;
import art.arcane.auram.map.client.MapRegionSurfaceAccess;
import art.arcane.auram.map.client.SurfaceMapClient;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftblibrary.math.XZ;

import java.lang.ref.WeakReference;
import java.util.BitSet;

public final class MinimapTerrainUpload {
    private static final int CHUNK_SIZE = 16;
    private static final int REGION_CHUNKS = 32;
    private static final MapChunkFadeTexture FADE_TEXTURE = new MapChunkFadeTexture();
    private static MapChunkFade fade = new MapChunkFade();
    private static WeakReference<MapDimension> uploadedDimension = new WeakReference<>(null);
    private static int startChunkX;
    private static int startChunkZ;
    private static int side;

    private MinimapTerrainUpload() {}

    public static void draw(Runnable draw) {
        var dimension = uploadedDimension.get();
        if (!MinimapFeather.isLoaded() || dimension == null) {
            draw.run();
            return;
        }
        long now = System.nanoTime();
        SurfaceMapClient.drawMinimapOverview(dimension, startChunkX, startChunkZ, side, fade, now,
                () -> FADE_TEXTURE.draw(fade, now, draw));
    }

    public static void upload(MapDimension dimension, int chunkX, int chunkZ, int span, boolean blur,
                              boolean freshTexture, long now) {
        if (freshTexture) {
            fade = new MapChunkFade();
            FADE_TEXTURE.clear();
        }
        uploadedDimension = new WeakReference<>(dimension);
        startChunkX = chunkX - span / 2;
        startChunkZ = chunkZ - span / 2;
        side = span;
        var present = new BitSet(span * span);
        var complete = new BitSet(span * span);

        // Keep the region images and matching coverage alive throughout the uploads.
        synchronized (dimension.getManager().lock) {
            int endX = startChunkX + span;
            int endZ = startChunkZ + span;
            for (int z = startChunkZ; z < endZ;) {
                int regionZ = Math.floorMod(z, REGION_CHUNKS);
                int height = Math.min(REGION_CHUNKS - regionZ, endZ - z);
                for (int x = startChunkX; x < endX;) {
                    int regionX = Math.floorMod(x, REGION_CHUNKS);
                    int width = Math.min(REGION_CHUNKS - regionX, endX - x);
                    var region = dimension.getRegion(XZ.regionFromChunk(x, z));
                    var image = region.getRenderedMapImage();
                    image.upload(0, (x - startChunkX) * CHUNK_SIZE, (z - startChunkZ) * CHUNK_SIZE,
                            regionX * CHUNK_SIZE, regionZ * CHUNK_SIZE, width * CHUNK_SIZE, height * CHUNK_SIZE,
                            blur, false, false, false);
                    var coverage = ((MapRegionSurfaceAccess) region).auram$rasterCoverage();
                    if (coverage != null) {
                        for (int row = 0; row < height; row++) {
                            for (int column = 0; column < width; column++) {
                                int source = (regionZ + row) * REGION_CHUNKS + regionX + column;
                                int target = (z - startChunkZ + row) * span + x - startChunkX + column;
                                if (coverage.present().get(source)) present.set(target);
                                if (coverage.complete().get(source)) complete.set(target);
                            }
                        }
                    }
                    x += width;
                }
                z += height;
            }
        }
        fade.update(startChunkX, startChunkZ, span, new MapChunkFade.Coverage(present, complete), now);
        FADE_TEXTURE.update(fade, span, now);
        SurfaceMapClient.invalidateMinimapOverview();
    }
}
