package art.arcane.auram.map.client;

import art.arcane.auram.map.SurfaceTile;
import com.mojang.blaze3d.platform.NativeImage;

public interface MapRegionSurfaceAccess {
    MapTerrainTransition auram$terrainTransition();

    int auram$fullscreenTexture(RegionMapSurfaceAccess map);

    void auram$publishRaster(NativeImage destination, NativeImage raster);

    void auram$markStreamOnly();

    boolean auram$isStreamOnly();

    /** Returns true on the first shared tile installed in this image. */
    boolean auram$install(int slot, SurfaceTile tile);

    SurfaceTile[] auram$tiles();
}
