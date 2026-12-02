package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.client.MapRegionSurfaceAccess;
import art.arcane.auram.map.client.FtbChunksSurface;
import art.arcane.auram.map.client.MapChunkFade;
import art.arcane.auram.map.client.MapChunkFadeTexture;
import art.arcane.auram.map.client.MapTileFadeRenderer;
import art.arcane.auram.map.client.RegionMapSurfaceAccess;
import art.arcane.auram.map.SurfaceTile;
import art.arcane.auram.map.client.SurfaceMapClient;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftbchunks.client.map.MapRegionData;
import net.minecraft.client.gui.GuiGraphics;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.BitSet;

@Mixin(value = MapRegion.class, remap = false)
abstract class MapRegionSurfaceMixin implements MapRegionSurfaceAccess {
    @Shadow private NativeImage renderedMapImage;
    @Shadow private int renderedMapImageTextureId;
    @Shadow private boolean updateRenderedMapImage;
    @Shadow private boolean updateRenderedMapTexture;
    @Shadow private boolean renderingMapImage;
    @Shadow private boolean mapImageLoaded;

    @Unique private volatile boolean auram$rasterReady;
    @Unique private volatile boolean auram$preparationQueued;
    @Unique private volatile SurfaceTile[] auram$surfaceTiles;
    @Unique private volatile boolean auram$streamOnly;
    @Unique private SurfaceTile[] auram$installedColumns;
    @Unique private MapRegionData auram$columnData;
    @Unique private volatile MapChunkFade.Coverage auram$rasterCoverage;
    @Unique private MapChunkFade auram$chunkFade;
    @Unique private MapChunkFadeTexture auram$fadeTexture;

    @Override
    public boolean auram$drawChunkFade(GuiGraphics graphics, int x, int y, int width, int height, int shade) {
        return auram$fadeTexture != null
                && MapTileFadeRenderer.drawChunks(auram$chunkFade, auram$fadeTexture, graphics, x, y, width, height, shade);
    }

    @Override
    public boolean auram$coversChunks(int x, int z, int endX, int endZ, long now) {
        return auram$chunkFade != null && !auram$rasterReady && auram$chunkFade.covers(x, z, endX, endZ, now);
    }

    @Override
    public MapChunkFade.Coverage auram$rasterCoverage() {
        return auram$rasterCoverage;
    }

    @Override
    public int auram$fullscreenTexture(RegionMapSurfaceAccess map) {
        MapRegion region = (MapRegion) (Object) this;
        long now = System.nanoTime();
        if (auram$rasterReady && !renderingMapImage && renderedMapImage != null) {
            if (map.auram$takeRegionWork()) {
                synchronized (region.dimension.getManager().lock) {
                    if (auram$rasterReady && !renderingMapImage && renderedMapImage != null) {
                        if (renderedMapImageTextureId == -1) {
                            renderedMapImageTextureId = FTBChunksClient.INSTANCE.generateTextureId(512, 512);
                        }
                        RenderSystem.bindTextureForSetup(renderedMapImageTextureId);
                        renderedMapImage.upload(0, 0, 0, false);
                        if (auram$rasterCoverage != null) {
                            if (auram$chunkFade == null) {
                                auram$chunkFade = new MapChunkFade();
                                auram$fadeTexture = new MapChunkFadeTexture();
                            }
                            auram$chunkFade.update(region.pos.x() * 32, region.pos.z() * 32, 32, auram$rasterCoverage, now);
                            auram$fadeTexture.update(auram$chunkFade, 32, now);
                        }
                        mapImageLoaded = true;
                        updateRenderedMapTexture = false;
                        auram$rasterReady = false;
                    }
                }
            }
        } else if (!auram$preparationQueued && !renderingMapImage
                && (renderedMapImage == null || updateRenderedMapImage) && map.auram$takeRegionWork()) {
            auram$preparationQueued = true;
            FTBChunksClient.MAP_EXECUTOR.execute(() -> {
                try {
                    if (!region.dimension.getManager().isInvalid()) region.getRenderedMapImage();
                } finally {
                    auram$preparationQueued = false;
                }
            });
        }
        // An existing texture already contains a complete image, even when a repaint is queued.
        return renderedMapImageTextureId;
    }

    @WrapOperation(method = "getRenderedMapImage", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Ldev/ftb/mods/ftbchunks/client/map/MapRegion;mapImageLoaded:Z"))
    private void auram$keepPreviousTextureVisible(MapRegion region, boolean loaded, Operation<Void> original) {
        if (loaded || !mapImageLoaded) original.call(region, loaded);
    }

    @Override
    public void auram$publishRaster(NativeImage destination, NativeImage raster, BitSet knownAir) {
        MapRegion region = (MapRegion) (Object) this;
        var coverage = MapChunkFade.Coverage.scan(32, raster::getPixelRGBA, knownAir);
        synchronized (region.dimension.getManager().lock) {
            if (destination == renderedMapImage) {
                destination.copyFrom(raster);
                auram$rasterCoverage = coverage;
            }
        }
    }

    @Inject(method = "afterImageRenderTask", at = @At("RETURN"))
    private void auram$markRasterReady(CallbackInfo ci) {
        // Publish the worker's completion after FTB has marked the texture dirty.
        auram$rasterReady = renderedMapImage != null;
    }

    @Override
    public void auram$markStreamOnly() {
        auram$streamOnly = true;
    }

    @Override
    public boolean auram$isStreamOnly() {
        return auram$streamOnly;
    }

    @Inject(method = "markDirty", at = @At("HEAD"))
    private void auram$hasNativeData(CallbackInfo ci) {
        auram$streamOnly = false;
    }

    @Override
    public boolean auram$install(int slot, SurfaceTile tile) {
        MapRegion region = (MapRegion) (Object) this;
        synchronized (region.dimension.getManager().lock) {
            var previous = auram$surfaceTiles;
            var next = previous == null ? new SurfaceTile[16] : previous.clone();
            next[slot] = tile;
            auram$surfaceTiles = next;
            region.update(false);
            if (tile.version().detailed() != 0) auram$refreshNeighbors(region, slot);
            return previous == null;
        }
    }

    @Inject(method = "getDataBlockingNoSync", at = @At("RETURN"))
    private void auram$installStreamedColumns(CallbackInfoReturnable<MapRegionData> ci) {
        var tiles = auram$surfaceTiles;
        if (tiles == null || !SurfaceMapClient.active()) return;
        var data = ci.getReturnValue();
        if (auram$columnData != data) {
            auram$columnData = data;
            auram$installedColumns = new SurfaceTile[tiles.length];
        }
        var region = (MapRegion) (Object) this;
        for (int i = 0; i < tiles.length; i++) {
            var tile = tiles[i];
            if (tile != null && tile.version().detailed() != 0 && tile != auram$installedColumns[i]
                    && FtbChunksSurface.installColumns(region, data, i, tile)) {
                auram$installedColumns[i] = tile;
            }
        }
    }

    @Unique
    private static void auram$refreshNeighbors(MapRegion region, int slot) {
        int x = slot % 4;
        int z = slot / 4;
        int west = x == 0 ? -1 : 0;
        int east = x == 3 ? 1 : 0;
        int north = z == 0 ? -1 : 0;
        int south = z == 3 ? 1 : 0;
        for (int dz = north; dz <= south; dz++) {
            for (int dx = west; dx <= east; dx++) {
                if (dx == 0 && dz == 0) continue;
                var neighbor = region.dimension.getRegions().get(region.pos.offset(dx, dz));
                if (neighbor != null) neighbor.update(false);
            }
        }
    }

    @Override
    public SurfaceTile[] auram$tiles() {
        return auram$surfaceTiles;
    }

    @Inject(method = "releaseMapImage", at = @At("HEAD"))
    private void auram$releaseSurface(CallbackInfo ci) {
        auram$rasterReady = false;
        auram$rasterCoverage = null;
        auram$chunkFade = null;
        var fadeTexture = auram$fadeTexture;
        auram$fadeTexture = null;
        if (fadeTexture != null) {
            if (RenderSystem.isOnRenderThread()) fadeTexture.clear();
            else RenderSystem.recordRenderCall(fadeTexture::clear);
        }
        MapRegion region = (MapRegion) (Object) this;
        synchronized (region.dimension.getManager().lock) {
            var previous = auram$surfaceTiles;
            auram$surfaceTiles = null;
            auram$installedColumns = null;
            auram$columnData = null;
            if (previous != null) {
                for (int slot = 0; slot < previous.length; slot++) {
                    if (previous[slot] != null) {
                        var key = new SurfaceTile.Key(region.dimension.dimension.location(),
                                region.pos.x() * 4 + slot % 4, region.pos.z() * 4 + slot / 4);
                        SurfaceMapClient.ftbImageReleased(key);
                    }
                }
            }
        }
    }
}
