package art.arcane.auram.origin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Iterator;

enum OriginSpawn {
    HOLT(Level.NETHER, ResourceLocation.fromNamespaceAndPath("regions_unexplored", "infernal_holt")),
    TWILIGHT(ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("twilightforest", "twilight_forest")),
            ResourceLocation.fromNamespaceAndPath("twilightforest", "mushroom_forest")),
    VIGILANT_FOREST(ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("midnight", "the_midnight")),
            ResourceLocation.fromNamespaceAndPath("midnight", "towering_vigilant_forest")),
    AETHER(ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("aether", "the_aether")), null);

    private static final int SEARCH_RADIUS_CHUNKS = 192;
    private static final int COLUMNS_PER_TICK = 128;
    private static final long SEARCH_BUDGET_NANOS = 2_000_000;
    private static final int LAVA_SEA_CLEARANCE = 35;
    private static final int NETHER_PREFERRED_Y = 60;
    private final ResourceKey<Level> dimension;
    private final ResourceKey<Biome> biome;

    OriginSpawn(ResourceKey<Level> dimension, ResourceLocation biome) {
        this.dimension = dimension;
        this.biome = biome == null ? null : ResourceKey.create(Registries.BIOME, biome);
    }

    static OriginSpawn forOrigin(ResourceLocation id) {
        if (OriginApi.HELL.equals(id)) return HOLT;
        if (OriginApi.ARCANE.equals(id)) return TWILIGHT;
        if (OriginApi.UMBRAL.equals(id)) return VIGILANT_FOREST;
        if (OriginApi.CLOUD.equals(id)) return AETHER;
        return null;
    }

    ServerLevel level(MinecraftServer server) {
        return server.getLevel(dimension);
    }

    ResourceKey<Level> dimension() {
        return dimension;
    }

    boolean in(Level level) {
        return dimension.equals(level.dimension());
    }

    boolean available(MinecraftServer server) {
        var level = level(server);
        return level != null && (biome == null || level.registryAccess().registryOrThrow(Registries.BIOME).containsKey(biome.location()));
    }

    private int minY(ServerLevel level) {
        if (this == HOLT) return Math.max(level.getMinBuildHeight() + 4, LAVA_SEA_CLEARANCE);
        if (this == TWILIGHT) return Math.max(level.getMinBuildHeight() + 16, level.getSeaLevel());
        return level.getMinBuildHeight();
    }

    private int maxY(ServerLevel level) {
        return Math.min(level.getMaxBuildHeight(), level.getMinBuildHeight() + level.dimensionType().logicalHeight()) - 5;
    }

    final class Search implements OriginStart.SpawnSearch {
        private final Iterator<BlockPos.MutableBlockPos> columns;
        private final int[] heights;
        private final ChunkPos origin;
        private final int stride = OriginSpawn.this == HOLT ? 1 : 2;

        Search(ServerLevel level) {
            origin = new ChunkPos(level.getSharedSpawnPos());
            columns = BlockPos.spiralAround(BlockPos.ZERO, SEARCH_RADIUS_CHUNKS, Direction.EAST, Direction.SOUTH).iterator();
            int min = minY(level);
            int max = maxY(level);
            int preferredY = OriginSpawn.this == HOLT ? NETHER_PREFERRED_Y : level.getSeaLevel() + 24;
            heights = biome == null || min > max ? new int[0]
                    : Mth.outFromOrigin(Mth.clamp(preferredY, min, max), min, max, OriginSpawn.this == HOLT ? 8 : 16).toArray();
        }

        @Override
        public BlockPos nextCandidate(ServerLevel level) {
            long end = System.nanoTime() + SEARCH_BUDGET_NANOS;
            for (int column = 0; column < COLUMNS_PER_TICK && !exhausted(); column++) {
                var cell = columns.next();
                var chunk = new ChunkPos(origin.x + cell.getX() * stride, origin.z + cell.getZ() * stride);
                var center = chunk.getMiddleBlockPosition(0);
                if (level.getWorldBorder().isWithinBounds(center)) {
                    if (biome == null) return center;
                    int x = QuartPos.fromBlock(center.getX());
                    int z = QuartPos.fromBlock(center.getZ());
                    // Probe the generator before asking it to load chunks. The landing also checks the actual biome.
                    for (int y : heights) {
                        if (level.getUncachedNoiseBiome(x, QuartPos.fromBlock(y), z).is(biome)) return center.atY(y);
                    }
                }
                if (System.nanoTime() - end >= 0) break;
            }
            return null;
        }

        @Override
        public boolean exhausted() {
            return !columns.hasNext() || (biome != null && heights.length == 0);
        }

        @Override
        public BlockPos landing(ServerLevel level, BlockPos candidate) {
            return OriginSpawn.this.landing(level, candidate);
        }
    }

    BlockPos landing(ServerLevel level, BlockPos candidate) {
        if (this == HOLT) return netherLanding(level, candidate, true);
        return surfaceLanding(level, new ChunkPos(candidate).getMiddleBlockPosition(candidate.getY()),
                this == VIGILANT_FOREST ? 8 : 16, true);
    }

    BlockPos respawnNearby(ServerLevel level, BlockPos center) {
        if (this != HOLT) {
            boolean requireBiome = this == VIGILANT_FOREST;
            if (level.getWorldBorder().isWithinBounds(center) && surfaceGround(level, center)
                    && (!requireBiome || matchesBiome(level, center))) return center;
            return surfaceLanding(level, center, 16, requireBiome);
        }
        for (var pos : BlockPos.withinManhattan(center, 6, 3, 6)) {
            if (pos.getY() >= minY(level) && pos.getY() <= maxY(level) && level.getWorldBorder().isWithinBounds(pos)
                    && OriginHome.safeGround(level, pos) && roomToWalk(level, pos)) return pos.immutable();
        }
        return netherLanding(level, center.atY(NETHER_PREFERRED_Y), false);
    }

    private BlockPos surfaceLanding(ServerLevel level, BlockPos center, int radius, boolean requireBiome) {
        BlockPos fallback = null;
        for (var column : BlockPos.spiralAround(center, radius, Direction.EAST, Direction.SOUTH)) {
            if (!level.getWorldBorder().isWithinBounds(column)) continue;
            var position = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (!surfaceGround(level, position) || (requireBiome && !matchesBiome(level, position))) continue;
            if (this != TWILIGHT || level.getBlockState(position.below()).is(Blocks.GRASS_BLOCK)) return position;
            if (fallback == null) fallback = position;
        }
        return fallback;
    }

    private boolean matchesBiome(ServerLevel level, BlockPos position) {
        return biome == null || level.getBiome(position).is(biome);
    }

    boolean surfaceGround(ServerLevel level, BlockPos position) {
        if (position.getY() < minY(level) || level.isOutsideBuildHeight(position.above())
                || !OriginHome.safeGround(level, position)) return false;
        var floor = level.getBlockState(position.below());
        if (this == TWILIGHT && (floor.is(Blocks.RED_MUSHROOM_BLOCK) || floor.is(Blocks.BROWN_MUSHROOM_BLOCK)
                || floor.is(Blocks.MUSHROOM_STEM))) return false;
        return !floor.is(BlockTags.LOGS) && !floor.is(BlockTags.LEAVES) && roomToWalk(level, position);
    }

    private BlockPos netherLanding(ServerLevel level, BlockPos candidate, boolean requireHolt) {
        var chunk = new ChunkPos(candidate);
        var cursor = new BlockPos.MutableBlockPos();
        int[] heights = Mth.outFromOrigin(candidate.getY(), minY(level), maxY(level), 1).toArray();
        for (int y : heights) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
                    cursor.set(x, y, z);
                    if (OriginHome.safeGround(level, cursor) && level.getWorldBorder().isWithinBounds(cursor)
                            && (!requireHolt || level.getBiome(cursor).is(biome)) && roomToWalk(level, cursor)) return cursor.immutable();
                }
            }
        }
        return null;
    }

    private static boolean roomToWalk(ServerLevel level, BlockPos pos) {
        int walkable = 0;
        for (var direction : Direction.Plane.HORIZONTAL) {
            var adjacent = pos.relative(direction);
            if (OriginHome.hazard(level.getBlockState(adjacent)) || OriginHome.hazard(level.getBlockState(adjacent.above()))
                    || OriginHome.hazard(level.getBlockState(adjacent.below()))) return false;
            if (OriginHome.safeGround(level, adjacent)) walkable++;
        }
        return walkable >= 2;
    }
}
