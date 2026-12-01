package art.arcane.auram.origin;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.List;

public final class DuneAirship {
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();
    static final ResourceKey<Level> ATUM =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("atum", "atum"));
    private static final String MOD = "integrated_villages";
    private static final String VILLAGE = "airship_village/";
    private static final ResourceLocation CARGO = ResourceLocation.fromNamespaceAndPath(MOD, VILLAGE + "ship/airship_village_cargo");
    private static final ResourceLocation VILLAGER = ResourceLocation.fromNamespaceAndPath(MOD, VILLAGE + "mobs/airship_village_villager");
    private static final ResourceLocation GUARD = ResourceLocation.fromNamespaceAndPath(MOD, VILLAGE + "mobs/airship_village_villager_guard");
    private static final ResourceLocation PROCESSORS = ResourceLocation.fromNamespaceAndPath(MOD, "airship_village_processor");
    private static final BlockPos CARGO_LANDING = new BlockPos(19, 22, 34);
    private static final BlockPos FARMHOUSE_DECK = new BlockPos(3, 10, 17);
    private static final BlockIgnoreProcessor SHIP_MARKERS = new BlockIgnoreProcessor(List.of(
            Blocks.AIR, Blocks.CAVE_AIR, Blocks.VOID_AIR,
            Blocks.STRUCTURE_BLOCK, Blocks.STRUCTURE_VOID));
    private static final BlockIgnoreProcessor CREW_MARKERS = new BlockIgnoreProcessor(List.of(
            Blocks.AIR, Blocks.CAVE_AIR, Blocks.VOID_AIR,
            Blocks.STRUCTURE_BLOCK, Blocks.STRUCTURE_VOID, Blocks.JIGSAW));
    static final int CHUNK_RADIUS = 2;
    static final float DECK_HEADING = 90;

    private DuneAirship() {}

    static ServerLevel level(MinecraftServer server) {
        return server.getLevel(ATUM);
    }

    static boolean available(MinecraftServer server) {
        var level = level(server);
        return level != null && (Dock.get(level).cargo != null || level.getStructureManager().get(CARGO).isPresent());
    }

    static BlockPos stagingPosition(ServerLevel level) {
        var dock = Dock.get(level);
        if (dock.cargo != null) return dock.cargo.offset(CARGO_LANDING);
        if (dock.farmhouse != null) {
            // Give the larger hull its own footprint in worlds that already have the farmhouse.
            for (var direction : Direction.Plane.HORIZONTAL) {
                var center = dock.farmhouse.relative(direction, 80);
                var chunkCenter = new ChunkPos(center).getMiddleBlockPosition(0);
                if (level.getWorldBorder().isWithinBounds(chunkCenter.offset(-20, 0, -34))
                        && level.getWorldBorder().isWithinBounds(chunkCenter.offset(20, 0, 34))) return chunkCenter;
            }
        }
        return new ChunkPos(level.getSharedSpawnPos()).getMiddleBlockPosition(0);
    }

    /** The caller holds tickets for the entire cargo ship footprint. */
    static BlockPos prepare(ServerLevel level, ChunkPos staging) {
        var dock = Dock.get(level);
        if (dock.cargo != null) return cargoSpawn(level, dock.cargo);

        var template = level.getStructureManager().get(CARGO).orElse(null);
        if (template == null) return null;
        var size = template.getSize();
        int x = staging.getMiddleBlockX() - size.getX() / 2;
        int z = staging.getMiddleBlockZ() - size.getZ() / 2;
        var minCorner = new BlockPos(x, 0, z);
        var maxCorner = minCorner.offset(size.getX() - 1, 0, size.getZ() - 1);
        var min = new ChunkPos(minCorner);
        var max = new ChunkPos(maxCorner);
        if (min.x < staging.x - CHUNK_RADIUS || max.x > staging.x + CHUNK_RADIUS
                || min.z < staging.z - CHUNK_RADIUS || max.z > staging.z + CHUNK_RADIUS
                || !level.getWorldBorder().isWithinBounds(minCorner) || !level.getWorldBorder().isWithinBounds(maxCorner)) {
            LOGGER.warn("Dune airship {} cannot fit in the staging area at {}", CARGO, staging);
            return null;
        }

        int y = 80;
        // Keep the hull above existing terrain, structures and builds throughout its footprint.
        for (int dz = 0; dz < size.getZ(); dz++) {
            for (int dx = 0; dx < size.getX(); dx++) {
                y = Math.max(y, level.getHeight(Heightmap.Types.WORLD_SURFACE, x + dx, z + dz) + 3);
            }
        }
        if (y + size.getY() > level.getMaxBuildHeight()) {
            LOGGER.warn("No clear vertical space for the Dune airship at {}", staging);
            return null;
        }

        var start = new BlockPos(x, y, z);
        var settings = new StructurePlaceSettings().setKeepLiquids(false)
                .addProcessor(SHIP_MARKERS).addProcessor(JigsawReplacementProcessor.INSTANCE);
        var processors = level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST).get(PROCESSORS);
        if (processors != null) processors.list().forEach(settings::addProcessor);
        if (!template.placeInWorld(level, start, start, settings, level.getRandom(), Block.UPDATE_CLIENTS)) return null;
        placeCrew(level, template, start);
        dock.cargo = start;
        dock.setDirty();
        var spawn = cargoSpawn(level, start);
        if (spawn == null) LOGGER.warn("Dune airship {} has no safe deck near {}", CARGO, start.offset(CARGO_LANDING));
        return spawn;
    }

    private static void placeCrew(ServerLevel level, StructureTemplate ship, BlockPos start) {
        var settings = new StructurePlaceSettings().addProcessor(CREW_MARKERS);
        var templates = level.getStructureManager();
        var villager = templates.get(VILLAGER).orElse(null);
        var guard = templates.get(GUARD).orElse(null);
        for (var marker : ship.filterBlocks(start, settings, Blocks.JIGSAW)) {
            if (marker.nbt() == null) continue;
            var crew = switch (marker.nbt().getString("pool")) {
                case MOD + ":" + VILLAGE + "villager" -> villager;
                case MOD + ":" + VILLAGE + "villager_guard" -> guard;
                default -> null;
            };
            if (crew != null) {
                // The crew templates' entities stand one block above their connector.
                var connector = marker.pos().below();
                crew.placeInWorld(level, connector, connector, settings, level.getRandom(), Block.UPDATE_CLIENTS);
            }
        }
    }

    static BlockPos home(ServerLevel level) {
        var dock = Dock.get(level);
        if (dock.cargo != null) {
            var deck = cargoSpawn(level, dock.cargo);
            return deck != null ? deck : OriginHome.surfaceLanding(level, dock.cargo.offset(-18, 0, 34));
        }
        if (dock.farmhouse == null) return OriginHome.surfaceLanding(level, level.getSharedSpawnPos());
        var cabin = cabinSpawn(level, dock.farmhouse);
        return cabin != null ? cabin : OriginHome.surfaceLanding(level, dock.farmhouse.west(16));
    }

    static BlockPos cargoSpawn(BlockGetter level, BlockPos start) {
        // The birch fore-aft walkway is within the hull and clear on both sides.
        for (var pos : BlockPos.withinManhattan(start.offset(CARGO_LANDING), 5, 1, 8)) {
            if (!OriginHome.safeGround(level, pos)) continue;
            int exits = 0;
            for (var direction : Direction.Plane.HORIZONTAL) {
                if (OriginHome.safeGround(level, pos.relative(direction))) exits++;
            }
            if (exits >= 2) return pos.immutable();
        }
        return null;
    }

    static BlockPos cabinSpawn(BlockGetter level, BlockPos deck) {
        var start = deck.subtract(FARMHOUSE_DECK);
        var min = start.offset(2, 6, 6);
        var max = start.offset(10, 9, 27);
        for (var bed : BlockPos.betweenClosed(min, max)) {
            if (!(level.getBlockState(bed).getBlock() instanceof BedBlock)) continue;
            for (var pos : BlockPos.withinManhattan(bed, 4, 1, 4)) {
                if (pos.getX() < min.getX() || pos.getX() > max.getX() || pos.getY() < min.getY()
                        || pos.getY() > max.getY() || pos.getZ() < min.getZ() || pos.getZ() > max.getZ()) continue;
                if (safeCabin(level, pos)) return pos.immutable();
            }
        }
        // The cabin can still be usable after the beds have been moved.
        for (var pos : BlockPos.betweenClosed(min, max)) {
            if (safeCabin(level, pos)) return pos.immutable();
        }
        return null;
    }

    private static boolean safeCabin(BlockGetter level, BlockPos pos) {
        if (!OriginHome.safeGround(level, pos)) return false;
        boolean roof = false;
        for (int height = 2; height <= 3; height++) {
            var overhead = pos.above(height);
            var state = level.getBlockState(overhead);
            if (state.is(Blocks.SCAFFOLDING) || state.getCollisionShape(level, overhead).isEmpty()) continue;
            roof = true;
            break;
        }
        if (!roof) return false;
        for (var direction : Direction.Plane.HORIZONTAL) {
            if (OriginHome.safeGround(level, pos.relative(direction))) return true;
        }
        return false;
    }

    private static final class Dock extends SavedData {
        private BlockPos farmhouse;
        private BlockPos cargo;

        static Dock get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(tag -> {
                var dock = new Dock();
                if (tag.contains("deck")) dock.farmhouse = BlockPos.of(tag.getLong("deck"));
                if (tag.contains("cargo")) dock.cargo = BlockPos.of(tag.getLong("cargo"));
                return dock;
            }, Dock::new, "auram_dune_airship");
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            if (farmhouse != null) tag.putLong("deck", farmhouse.asLong());
            if (cargo != null) tag.putLong("cargo", cargo.asLong());
            return tag;
        }
    }
}
