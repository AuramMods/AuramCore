package art.arcane.auram.map.client;

import art.arcane.auram.map.SurfaceMapView;
import art.arcane.auram.map.SurfaceColumns;
import art.arcane.auram.map.SurfaceOverview;
import art.arcane.auram.map.SurfaceTile;
import art.arcane.auram.mixin.ftbchunks.LargeMapSurfaceAccess;
import dev.ftb.mods.ftbchunks.FTBChunksWorldConfig;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.FTBChunksClientConfig;
import dev.ftb.mods.ftbchunks.client.gui.ChunkScreen;
import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.map.MapChunk;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftbchunks.client.map.MapRegionData;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.ui.ScreenWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;


public final class FtbChunksSurface implements SurfaceMapRenderer {
    private static final int REGION_TILES = 32 / SurfaceTile.CHUNKS;

    @Override
    public SurfaceMapView view(Minecraft minecraft, LocalPlayer player) {
        var dimension = player.level().dimension().location();
        if (minecraft.screen instanceof ScreenWrapper screen) {
            if (screen.getGui() instanceof LargeMapScreen large && FTBChunksWorldConfig.playerHasMapStage(player)) {
                return ((RegionMapSurfaceAccess) ((LargeMapSurfaceAccess) (Object) large).auram$regionPanel()).auram$view();
            }
            if (screen.getGui() instanceof ChunkScreen) {
                ChunkPos center = player.chunkPosition();
                return SurfaceMapRenderer.blocks(dimension, player.getBlockX(), player.getBlockZ(),
                        (center.x - 7) * 16, (center.z - 7) * 16, (center.x + 8) * 16 - 1, (center.z + 8) * 16 - 1);
            }
        }
        if (minecraft.screen != null || minecraft.options.hideGui || !FTBChunksClientConfig.MINIMAP_ENABLED.get()
                || FTBChunksClientConfig.MINIMAP_VISIBILITY.get() == 0 || !FTBChunksWorldConfig.shouldShowMinimap(player)) {
            return null;
        }
        double radius = 112 / FTBChunksClient.INSTANCE.getZoom();
        return fullscreenView(dimension, player.getX() - radius, player.getZ() - radius, 2 * radius, 2 * radius);
    }

    public static SurfaceMapView fullscreenView(ResourceLocation dimension, double minX, double minZ,
                                                double width, double height) {
        return SurfaceMapRenderer.blocks(dimension, Mth.floor(minX + width / 2), Mth.floor(minZ + height / 2),
                Mth.floor(minX), Mth.floor(minZ), Mth.ceil(minX + width) - 1, Mth.ceil(minZ + height) - 1);
    }

    @Override
    public boolean apply(SurfaceTile.Key key, SurfaceTile tile) {
        MapDimension dimension = MapDimension.getCurrent().orElse(null);
        if (dimension == null || !dimension.dimension.location().equals(key.dimension())) {
            return false;
        }
        var position = XZ.of(Math.floorDiv(key.x(), REGION_TILES), Math.floorDiv(key.z(), REGION_TILES));
        boolean firstSharedTile;
        synchronized (dimension.getManager().lock) {
            var regions = dimension.getRegions();
            MapRegion region = regions.get(position);
            if (region == null) {
                region = new MapRegion(dimension, position);
                ((MapRegionSurfaceAccess) region).auram$markStreamOnly();
                regions.put(position, region);
            }
            int slot = Math.floorMod(key.x(), REGION_TILES) + Math.floorMod(key.z(), REGION_TILES) * REGION_TILES;
            firstSharedTile = ((MapRegionSurfaceAccess) region).auram$install(slot, tile);
        }
        if (firstSharedTile && Minecraft.getInstance().screen instanceof ScreenWrapper screen
                && screen.getGui() instanceof LargeMapScreen large && large.currentDimension().equals(dimension.dimension)) {
            ((RegionMapSurfaceAccess) ((LargeMapSurfaceAccess) (Object) large).auram$regionPanel()).auram$addedRegion();
        }
        return true;
    }

    static void announceOverview(SurfaceOverview.Key key, SurfaceOverview tile) {
        MapDimension dimension = MapDimension.getCurrent().orElse(null);
        if (dimension == null || !dimension.dimension.location().equals(key.dimension())) return;
        boolean added = false;
        int pixelsPerRegion = 512 / key.span();
        int size = SurfaceOverview.SIZE;
        synchronized (dimension.getManager().lock) {
            var regions = dimension.getRegions();
            for (int z = 0; z < size; z += pixelsPerRegion) {
                for (int x = 0; x < size; x += pixelsPerRegion) {
                    var pos = XZ.of(Math.floorDiv(key.minX() * size + x * key.span(), 512),
                            Math.floorDiv(key.minZ() * size + z * key.span(), 512));
                    if (!regions.containsKey(pos) && anyOverviewColumns(tile.columns(), x, z, pixelsPerRegion)) {
                        var region = new MapRegion(dimension, pos);
                        ((MapRegionSurfaceAccess) region).auram$markStreamOnly();
                        regions.put(pos, region);
                        added = true;
                    }
                }
            }
        }
        if (added && Minecraft.getInstance().screen instanceof ScreenWrapper screen
                && screen.getGui() instanceof LargeMapScreen large && large.currentDimension().equals(dimension.dimension)) {
            ((RegionMapSurfaceAccess) ((LargeMapSurfaceAccess) (Object) large).auram$regionPanel()).auram$addedRegion();
        }
    }

    private static boolean anyOverviewColumns(SurfaceColumns columns, int x, int z, int span) {
        int size = SurfaceOverview.SIZE;
        for (int row = z; row < Math.min(size, z + span); row++) {
            for (int column = x; column < Math.min(size, x + span); column++) {
                if (columns.has(row * size + column)) return true;
            }
        }
        return false;
    }

    public static SurfaceTile tile(SurfaceTile[] tiles, int x, int z) {
        return tiles[x / SurfaceTile.CHUNKS + z / SurfaceTile.CHUNKS * REGION_TILES];
    }

    public static boolean hasNativeTerrain(MapChunk chunk) {
        // Claims can create a MapChunk before FTB has recorded any terrain for it.
        return chunk != null && chunk.getVersion() > 0;
    }

    public static boolean installColumns(MapRegion region, MapRegionData data, int tileIndex, SurfaceTile tile) {
        var world = Minecraft.getInstance().level;
        if (world == null) return false;
        var biomes = world.registryAccess().registryOrThrow(Registries.BIOME);
        var manager = region.dimension.getManager();
        for (long chunks = tile.version().detailed(); chunks != 0; chunks &= chunks - 1) {
            int slot = Long.numberOfTrailingZeros(chunks);
            int cx = tileIndex % REGION_TILES * SurfaceTile.CHUNKS + slot % SurfaceTile.CHUNKS;
            int cz = tileIndex / REGION_TILES * SurfaceTile.CHUNKS + slot / SurfaceTile.CHUNKS;
            if (hasNativeTerrain(region.getMapChunk(XZ.of(cx, cz)))) continue;
            var columns = tile.columns(slot);
            int rx = cx * 16;
            int rz = cz * 16;
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int local = z * 16 + x;
                    int index = (rz + z) * 512 + rx + x;
                    var biome = biomes.get(columns.biome(local));
                    if (biome == null) biome = biomes.getHolderOrThrow(Biomes.PLAINS).value();
                    data.height[index] = (short) columns.height(local);
                    data.waterLightAndBiome[index] = (short) ((columns.water(local) ? 0x8000 : 0)
                            | (manager.getBiomeColorIndex(biomes, biome, biome) & 0x7FF));
                    data.foliage[index] = biome.getFoliageColor();
                    data.grass[index] = biome.getGrassColor(region.pos.x() * 512 + rx + x,
                            region.pos.z() * 512 + rz + z);
                    data.water[index] = biome.getWaterColor();
                    data.setBlockIndex(index, manager.getBlockColorIndex(columns.block(local)));
                }
            }
        }
        return true;
    }

}
