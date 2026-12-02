package art.arcane.auram.map.client;

import art.arcane.auram.map.SurfaceTile;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphics;

import java.util.BitSet;

public interface MapRegionSurfaceAccess {
    boolean auram$drawChunkFade(GuiGraphics graphics, int x, int y, int width, int height, int shade);

    boolean auram$coversChunks(int x, int z, int endX, int endZ, long now);

    MapChunkFade.Coverage auram$rasterCoverage();

    int auram$fullscreenTexture(RegionMapSurfaceAccess map);

    void auram$publishRaster(NativeImage destination, NativeImage raster, BitSet knownAir);

    void auram$markStreamOnly();

    boolean auram$isStreamOnly();

    /** Returns true on the first shared tile installed in this image. */
    boolean auram$install(int slot, SurfaceTile tile);

    SurfaceTile[] auram$tiles();
}
