package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.client.MapRegionSurfaceAccess;
import art.arcane.auram.map.SurfaceTile;
import art.arcane.auram.map.client.FtbChunksSurface;
import art.arcane.auram.map.client.SurfaceMapClient;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.NativeImage;
import dev.ftb.mods.ftbchunks.client.map.MapChunk;
import dev.ftb.mods.ftbchunks.client.map.MapMode;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftbchunks.client.map.RenderMapImageTask;
import dev.ftb.mods.ftblibrary.math.XZ;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderMapImageTask.class, remap = false)
abstract class RenderMapSurfaceMixin {
    @Shadow @Final private MapRegion region;
    @Shadow private static boolean alwaysRenderChunksOnMap;
    @Unique private SurfaceTile[] auram$tiles;
    @Unique private boolean auram$drawShared;
    @Unique private NativeImage auram$raster;
    @Unique private NativeImage auram$destination;

    @WrapMethod(method = "runMapTask")
    private void auram$closeRaster(Operation<Void> original) {
        try {
            original.call();
        } finally {
            if (auram$raster != null) {
                auram$raster.close();
                auram$raster = null;
            }
            auram$destination = null;
        }
    }

    @Inject(method = "runMapTask", at = @At("HEAD"))
    private void auram$readSurface(CallbackInfo ci) {
        auram$tiles = SurfaceMapClient.active() ? ((MapRegionSurfaceAccess) region).auram$tiles() : null;
        auram$drawShared = false;
    }

    @ModifyVariable(method = "runMapTask", at = @At("STORE"), ordinal = 0)
    private MapMode auram$surfaceLayer(MapMode mode) {
        return SurfaceMapClient.active() ? MapMode.NONE : mode;
    }

    @WrapOperation(method = "runMapTask", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbchunks/client/map/MapRegion;getMapChunk(Ldev/ftb/mods/ftblibrary/math/XZ;)Ldev/ftb/mods/ftbchunks/client/map/MapChunk;"))
    private MapChunk auram$preferNativeTerrain(MapRegion region, XZ chunk, Operation<MapChunk> original) {
        MapChunk nativeChunk = original.call(region, chunk);
        auram$drawShared = false;
        if (auram$tiles == null || FtbChunksSurface.hasNativeTerrain(nativeChunk)) return nativeChunk;
        var tile = FtbChunksSurface.tile(auram$tiles, chunk.x(), chunk.z());
        int slot = SurfaceTile.slot(chunk.x(), chunk.z());
        if (tile == null || !tile.contains(slot)) return nativeChunk;
        if (tile.columns(slot) != null) {
            // Supply a transient chunk so FTB paints the columns without storing a second terrain copy.
            return nativeChunk == null ? new MapChunk(region, chunk) : nativeChunk;
        }
        auram$drawShared = true;
        return null;
    }

    @WrapOperation(method = "runMapTask", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbchunks/client/map/MapRegion;setRenderedMapImageRGBA(III)V"))
    private void auram$writeWorkerRaster(MapRegion region, int x, int z, int color, Operation<Void> original) {
        if (!auram$drawShared) auram$workRaster().setPixelRGBA(x, z, color);
    }

    @Inject(method = "runMapTask", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbchunks/client/map/MapRegion;afterImageRenderTask()V"))
    private void auram$paintSurface(CallbackInfo ci) {
        if (auram$tiles != null && SurfaceMapClient.active()) {
            FtbChunksSurface.paint(region, auram$workRaster(), auram$tiles, alwaysRenderChunksOnMap);
        }
        if (auram$raster != null) {
            ((MapRegionSurfaceAccess) region).auram$publishRaster(auram$destination, auram$raster);
        }
    }

    @Unique
    private NativeImage auram$workRaster() {
        if (auram$raster == null) {
            // Keep the image private during rasterization and preserve pixels the task skips.
            synchronized (region.dimension.getManager().lock) {
                auram$destination = region.getRenderedMapImage();
                auram$raster = new NativeImage(auram$destination.format(), auram$destination.getWidth(),
                        auram$destination.getHeight(), false);
                auram$raster.copyFrom(auram$destination);
            }
        }
        return auram$raster;
    }
}
