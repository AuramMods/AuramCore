package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.client.MapRegionSurfaceAccess;
import art.arcane.auram.map.client.FtbChunksSurface;
import art.arcane.auram.map.client.MapTileFades;
import art.arcane.auram.map.client.RegionMapSurfaceAccess;
import art.arcane.auram.map.SurfaceTile;
import art.arcane.auram.map.client.SurfaceMapClient;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.NativeImage;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftbchunks.client.map.MapRegionData;
import dev.ftb.mods.ftblibrary.ui.ScreenWrapper;
import net.minecraft.client.Minecraft;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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
    @Unique private boolean auram$uploadingFullscreenRaster;
    @Unique private volatile SurfaceTile[] auram$surfaceTiles;
    @Unique private volatile boolean auram$streamOnly;
    @Unique private SurfaceTile[] auram$installedColumns;
    @Unique private MapRegionData auram$columnData;
    @Unique private final MapTileFades auram$tileFades = new MapTileFades();

    @Override
    public MapTileFades auram$tileFades() {
        return auram$tileFades;
    }

    @Override
    public int auram$fullscreenTexture(RegionMapSurfaceAccess map) {
        MapRegion region = (MapRegion) (Object) this;
        if (auram$rasterReady && updateRenderedMapTexture && !renderingMapImage && renderedMapImage != null) {
            if (map.auram$takeRegionWork()) {
                auram$uploadingFullscreenRaster = true;
                try {
                    return region.getRenderedMapImageTextureId();
                } finally {
                    auram$uploadingFullscreenRaster = false;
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

    @WrapOperation(method = {"getRenderedMapImageTextureId", "uploadRenderedMapImage"},
            at = @At(value = "INVOKE",
                    target = "Ldev/ftb/mods/ftbchunks/client/map/MapRegion;getRenderedMapImage()Lcom/mojang/blaze3d/platform/NativeImage;"))
    private NativeImage auram$uploadCompletedRaster(MapRegion region, Operation<NativeImage> original) {
        if (auram$uploadingFullscreenRaster && renderedMapImage != null) return renderedMapImage;
        return original.call(region);
    }

    @WrapOperation(method = "getRenderedMapImage", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Ldev/ftb/mods/ftbchunks/client/map/MapRegion;mapImageLoaded:Z"))
    private void auram$keepPreviousTextureVisible(MapRegion region, boolean loaded, Operation<Void> original) {
        if (loaded || !mapImageLoaded) original.call(region, loaded);
    }

    @Override
    public void auram$publishRaster(NativeImage destination, NativeImage raster) {
        MapRegion region = (MapRegion) (Object) this;
        synchronized (region.dimension.getManager().lock) {
            if (destination == renderedMapImage) {
                destination.copyFrom(raster);
            }
        }
    }

    @Inject(method = "afterImageRenderTask", at = @At("RETURN"))
    private void auram$markRasterReady(CallbackInfo ci) {
        // Publish the worker's completion after FTB has marked the texture dirty.
        auram$rasterReady = renderedMapImage != null;
    }

    @WrapOperation(method = "uploadRenderedMapImage", at = @At(value = "INVOKE", remap = true,
            target = "Lcom/mojang/blaze3d/platform/NativeImage;upload(IIIZ)V"))
    private void auram$recordUploadedTiles(NativeImage image, int level, int x, int z, boolean close,
                                           Operation<Void> original) {
        MapRegion region = (MapRegion) (Object) this;
        boolean fullscreen = Minecraft.getInstance().screen instanceof ScreenWrapper screen
                && screen.getGui() instanceof LargeMapScreen map && map.currentDimension().equals(region.dimension.dimension);
        auram$tileFades.uploaded(index -> image.getPixelRGBA((index % 32) * 16 + 8, (index / 32) * 16 + 8) >>> 24 != 0,
                fullscreen, System.nanoTime());
        original.call(image, level, x, z, close);
        auram$rasterReady = false;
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
        auram$tileFades.releaseImage();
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
