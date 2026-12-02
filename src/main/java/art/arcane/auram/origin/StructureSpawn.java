package art.arcane.auram.origin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

import java.util.Iterator;

enum StructureSpawn {
    MANOR("trek:overworld/rare/wooden_manor", 8, 12, OriginStart.SPAWN_RADIUS),
    CASTLE("trek:overworld/rare/villager_castle", 5, 31, 2),
    CITADEL("aether_villages:olympic_citadel", 40, 15, OriginStart.SPAWN_RADIUS);

    private static final int SEARCH_REGIONS = 32;
    final ResourceKey<Structure> key;
    private final int floorOffset;
    private final int searchRadius;
    private final int landingChunkRadius;

    StructureSpawn(String path, int floorOffset, int searchRadius, int landingChunkRadius) {
        key = ResourceKey.create(Registries.STRUCTURE, ResourceLocation.parse(path));
        this.floorOffset = floorOffset;
        this.searchRadius = searchRadius;
        this.landingChunkRadius = landingChunkRadius;
    }

    static StructureSpawn forOrigin(ResourceLocation id) {
        if (OriginApi.ARISTOCRAT.equals(id)) return MANOR;
        if (OriginApi.CLOUD.equals(id)) return CITADEL;
        return OriginApi.KITCHEN_SINK.equals(id) ? CASTLE : null;
    }

    boolean available(ServerLevel level) {
        return level != null && level.registryAccess().registryOrThrow(Registries.STRUCTURE).containsKey(key.location());
    }

    OriginStart.SpawnSearch search(ServerLevel level) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(key).orElse(null);
        if (structure == null) return null;
        var state = level.getChunkSource().getGeneratorState();
        for (var placement : state.getPlacementsForStructure(structure)) {
            if (placement instanceof RandomSpreadStructurePlacement spread) return new Search(level, structure, state, spread);
        }
        return null;
    }

    private final class Search implements OriginStart.SpawnSearch {
        private final Holder<Structure> structure;
        private final ChunkGeneratorStructureState state;
        private final RandomSpreadStructurePlacement placement;
        private final Iterator<BlockPos.MutableBlockPos> regions;
        private BoundingBox piece;

        Search(ServerLevel level, Holder<Structure> structure, ChunkGeneratorStructureState state,
               RandomSpreadStructurePlacement placement) {
            this.structure = structure;
            this.state = state;
            this.placement = placement;
            var spawn = new ChunkPos(level.getSharedSpawnPos());
            var center = new BlockPos(Math.floorDiv(spawn.x, placement.spacing()), 0, Math.floorDiv(spawn.z, placement.spacing()));
            regions = BlockPos.spiralAround(center, SEARCH_REGIONS, Direction.EAST, Direction.SOUTH).iterator();
        }

        @Override
        public BlockPos nextCandidate(ServerLevel level) {
            if (piece != null) return piece.getCenter();
            long deadline = System.nanoTime() + 2_000_000;
            for (int i = 0; i < 8 && regions.hasNext(); i++) {
                var region = regions.next();
                int spacing = placement.spacing();
                var pos = placement.getPotentialStructureChunk(state.getLevelSeed(), region.getX() * spacing, region.getZ() * spacing);
                var center = pos.getMiddleBlockPosition(0);
                if (level.getWorldBorder().isWithinBounds(center) && placement.isStructureChunk(state, pos.x, pos.z)
                        && level.structureManager().checkStructurePresence(pos, structure.value(), false) != StructureCheckResult.START_NOT_PRESENT) {
                    return center;
                }
                if (System.nanoTime() - deadline >= 0) break;
            }
            return null;
        }

        @Override
        public boolean exhausted() {
            return piece == null && !regions.hasNext();
        }

        @Override
        public int chunkRadius() {
            return piece == null ? OriginStart.SPAWN_RADIUS : landingChunkRadius;
        }

        @Override
        public BlockPos landing(ServerLevel level, BlockPos candidate) {
            if (piece != null) {
                var bounds = piece;
                piece = null;
                var inside = indoors(level, bounds);
                return inside == null && StructureSpawn.this == MANOR ? outdoors(level, bounds, candidate) : inside;
            }
            var pos = new ChunkPos(candidate);
            var chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            var start = chunk == null ? null : chunk.getStartForStructure(structure.value());
            // A candidate chunk is usable only if the requested structure actually generated.
            if (start != null && start.isValid()) piece = start.getPieces().get(0).getBoundingBox();
            return null;
        }
    }

    private BlockPos indoors(ServerLevel level, BoundingBox bounds) {
        var center = bounds.getCenter();
        int first = Math.max(bounds.minY() + 1, level.getMinBuildHeight() + 1);
        int last = Math.min(bounds.maxY() - 2, level.getMaxBuildHeight() - 3);
        if (first > last) return null;
        int preferred = Mth.clamp(bounds.minY() + floorOffset, first, last);
        for (int y : Mth.outFromOrigin(preferred, first, last, 1).toArray()) {
            for (var column : BlockPos.spiralAround(center, searchRadius, Direction.EAST, Direction.SOUTH)) {
                var pos = column.atY(y);
                if (!bounds.isInside(pos) || !level.getWorldBorder().isWithinBounds(pos) || !OriginHome.safeGround(level, pos)) continue;
                var floor = level.getBlockState(pos.below());
                boolean builtFloor = floor.is(BlockTags.PLANKS) || floor.is(BlockTags.WOODEN_SLABS)
                        || floor.is(Blocks.STONE_BRICKS) || floor.is(Blocks.POLISHED_ANDESITE)
                        || this == CASTLE && (floor.is(Blocks.MOSSY_STONE_BRICKS) || floor.is(Blocks.CRACKED_STONE_BRICKS)
                        || floor.is(Blocks.COBBLESTONE) || floor.is(Blocks.POLISHED_BLACKSTONE_BRICKS))
                        || this == CITADEL && (floor.is(Blocks.WHITE_TERRACOTTA) || floor.is(Blocks.SMOOTH_QUARTZ)
                        || floor.is(Blocks.BRICKS));
                if (!builtFloor || !hasRoof(level, bounds, pos)) continue;
                int exits = 0;
                for (var direction : Direction.Plane.HORIZONTAL) {
                    if (bounds.isInside(pos.relative(direction)) && OriginHome.safeGround(level, pos.relative(direction))) exits++;
                }
                if (exits >= 2) return pos.immutable();
            }
        }
        return null;
    }

    private boolean hasRoof(ServerLevel level, BoundingBox bounds, BlockPos pos) {
        // The Citadel's central hall has a tall ceiling above its main floor.
        int roofReach = this == CITADEL ? 32 : 9;
        for (int y = pos.getY() + 2; y <= Math.min(bounds.maxY(), pos.getY() + roofReach); y++) {
            var ceiling = pos.atY(y);
            var state = level.getBlockState(ceiling);
            if (this == CITADEL ? state.isFaceSturdy(level, ceiling, Direction.DOWN)
                    : !state.getCollisionShape(level, ceiling).isEmpty()) return true;
        }
        return false;
    }

    private static BlockPos outdoors(ServerLevel level, BoundingBox bounds, BlockPos center) {
        // All columns in this radius fit in the three-by-three chunk window held by OriginStart.
        for (var column : BlockPos.spiralAround(center, 16, Direction.EAST, Direction.SOUTH)) {
            if (column.getX() >= bounds.minX() && column.getX() <= bounds.maxX()
                    && column.getZ() >= bounds.minZ() && column.getZ() <= bounds.maxZ()) continue;
            if (!level.getWorldBorder().isWithinBounds(column)) continue;
            var pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (!level.isOutsideBuildHeight(pos.above()) && OriginHome.safeGround(level, pos)) return pos;
        }
        return null;
    }
}
