package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.client.MapRegionSurfaceAccess;
import art.arcane.auram.map.SurfaceTile;
import art.arcane.auram.map.client.FtbChunksSurface;
import art.arcane.auram.map.client.SurfaceMapClient;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.NativeImage;
import dev.ftb.mods.ftbchunks.client.map.MapChunk;
import dev.ftb.mods.ftbchunks.client.map.MapMode;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftbchunks.client.map.MapRegionData;
import dev.ftb.mods.ftbchunks.client.map.RenderMapImageTask;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.snbt.config.BooleanValue;
import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.BitSet;
import java.util.function.IntPredicate;

@Mixin(value = RenderMapImageTask.class, remap = false)
abstract class RenderMapSurfaceMixin {
    @Shadow @Final private MapRegion region;
    @Unique private SurfaceTile[] auram$tiles;
    @Unique private NativeImage auram$raster;
    @Unique private NativeImage auram$destination;
    @Unique private final BitSet auram$knownAir = new BitSet();
    @Unique private final Int2BooleanOpenHashMap auram$airColors = new Int2BooleanOpenHashMap();
    @Unique private final IntPredicate auram$lookupAir = index ->
            region.dimension.getManager().getBlock(index).defaultBlockState().isAir();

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
            auram$knownAir.clear();
        }
    }

    @Inject(method = "runMapTask", at = @At("HEAD"))
    private void auram$readSurface(CallbackInfo ci) {
        auram$tiles = SurfaceMapClient.active() ? ((MapRegionSurfaceAccess) region).auram$tiles() : null;
    }

    @ModifyVariable(method = "runMapTask", at = @At("STORE"), ordinal = 0)
    private MapMode auram$surfaceLayer(MapMode mode) {
        return SurfaceMapClient.active() ? MapMode.NONE : mode;
    }

    @WrapOperation(method = "runMapTask", slice = @Slice(from = @At(value = "FIELD", target =
            "Ldev/ftb/mods/ftbchunks/client/FTBChunksClientConfig;CHUNK_GRID:Ldev/ftb/mods/ftblibrary/snbt/config/BooleanValue;")),
            at = @At(value = "INVOKE", ordinal = 0, target =
                    "Ldev/ftb/mods/ftblibrary/snbt/config/BooleanValue;get()Ljava/lang/Object;"))
    private Object auram$omitRasterGrid(BooleanValue grid, Operation<Object> original) {
        // This raster feeds both the region textures and the minimap.
        return false;
    }

    @WrapOperation(method = "runMapTask", slice = @Slice(from = @At(value = "INVOKE", target =
            "Ldev/ftb/mods/ftbchunks/client/map/MapManager;getBlockColor(I)Ldev/ftb/mods/ftbchunks/client/map/color/BlockColor;")),
            at = @At(value = "INVOKE", target = "Ldev/ftb/mods/ftbchunks/client/map/color/ColorUtils;convertToNative(I)I"),
            require = 1, allow = 1)
    private int auram$transparentAir(int color, Operation<Integer> original, @Local(name = "data") MapRegionData data,
                                     @Local(name = "index") int index, @Local(name = "hasWater") boolean hasWater) {
        if (hasWater) return original.call(color);
        int block = data.getBlockIndex(index);
        if (!auram$airColors.computeIfAbsent(block, auram$lookupAir)) return original.call(color);
        if (block != 0) auram$knownAir.set(index);
        return 0;
    }

    @WrapOperation(method = "runMapTask", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbchunks/client/map/MapRegion;getMapChunk(Ldev/ftb/mods/ftblibrary/math/XZ;)Ldev/ftb/mods/ftbchunks/client/map/MapChunk;"))
    private MapChunk auram$preferNativeTerrain(MapRegion region, XZ chunk, Operation<MapChunk> original) {
        MapChunk nativeChunk = original.call(region, chunk);
        if (auram$tiles == null || FtbChunksSurface.hasNativeTerrain(nativeChunk)) return nativeChunk;
        var tile = FtbChunksSurface.tile(auram$tiles, chunk.x(), chunk.z());
        int slot = SurfaceTile.slot(chunk.x(), chunk.z());
        if (tile == null || !tile.contains(slot)) return nativeChunk;
        // A transient chunk lets FTB paint the streamed columns without duplicating terrain.
        return nativeChunk == null ? new MapChunk(region, chunk) : nativeChunk;
    }

    @WrapOperation(method = "runMapTask", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbchunks/client/map/MapRegion;setRenderedMapImageRGBA(III)V"))
    private void auram$writeWorkerRaster(MapRegion region, int x, int z, int color, Operation<Void> original) {
        auram$workRaster().setPixelRGBA(x, z, color);
    }

    @Inject(method = "runMapTask", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbchunks/client/map/MapRegion;afterImageRenderTask()V"))
    private void auram$paintSurface(CallbackInfo ci) {
        if (auram$raster != null) {
            ((MapRegionSurfaceAccess) region).auram$publishRaster(auram$destination, auram$raster, auram$knownAir);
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
