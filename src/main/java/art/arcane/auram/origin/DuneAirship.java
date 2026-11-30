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
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.List;

public final class DuneAirship {
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();
    static final ResourceKey<Level> ATUM =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("atum", "atum"));
    private static final ResourceLocation TEMPLATE = ResourceLocation.fromNamespaceAndPath("integrated_villages",
            "airship_village/ship/airship_village_farmhouse");
    private static final BlockPos DECK = new BlockPos(3, 10, 17);
    private static final BlockIgnoreProcessor DECORATION = new BlockIgnoreProcessor(List.of(
            Blocks.AIR, Blocks.CAVE_AIR, Blocks.VOID_AIR,
            Blocks.STRUCTURE_BLOCK, Blocks.STRUCTURE_VOID, Blocks.JIGSAW, Blocks.CHEST, Blocks.BARREL));
    static final float DECK_HEADING = 90;

    private DuneAirship() {}

    static ServerLevel level(MinecraftServer server) {
        return server.getLevel(ATUM);
    }

    static boolean available(MinecraftServer server) {
        var level = level(server);
        return level != null && (Dock.get(level).deck != null || level.getStructureManager().get(TEMPLATE).isPresent());
    }

    static BlockPos stagingPosition(ServerLevel level) {
        var dock = Dock.get(level);
        return dock.deck != null ? dock.deck : new ChunkPos(level.getSharedSpawnPos()).getMiddleBlockPosition(0);
    }

    /** The caller holds tickets for the staging chunk and its eight neighbors. */
    static BlockPos prepare(ServerLevel level, ChunkPos staging) {
        var dock = Dock.get(level);
        if (dock.deck != null) return cabinSpawn(level, dock.deck);

        var template = level.getStructureManager().get(TEMPLATE).orElse(null);
        if (template == null) return null;
        var size = template.getSize();
        int x = staging.getMiddleBlockX() - size.getX() / 2;
        int z = staging.getMiddleBlockZ() - size.getZ() / 2;
        var min = new ChunkPos(new BlockPos(x, 0, z));
        var max = new ChunkPos(new BlockPos(x + size.getX() - 1, 0, z + size.getZ() - 1));
        if (min.x < staging.x - 1 || max.x > staging.x + 1 || min.z < staging.z - 1 || max.z > staging.z + 1) {
            LOGGER.warn("Dune airship template {} exceeds the loaded staging area", TEMPLATE);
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
        var deck = start.offset(DECK);
        var landing = deck.west(2);
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, landing.getX(), landing.getZ());
        var settings = new StructurePlaceSettings().setIgnoreEntities(true).addProcessor(DECORATION);
        if (!template.placeInWorld(level, start, start, settings, level.getRandom(), Block.UPDATE_CLIENTS)) return null;
        addScaffolding(level, landing, ground);
        dock.deck = deck;
        dock.setDirty();
        var cabin = cabinSpawn(level, deck);
        if (cabin == null) LOGGER.warn("Dune airship {} has no safe cabin near {}", TEMPLATE, deck);
        return cabin;
    }

    private static void addScaffolding(ServerLevel level, BlockPos landing, int ground) {
        var section = landing.atY(ground);
        if (!level.getBlockState(section.below()).isFaceSturdy(level, section.below(), Direction.UP)) return;
        var scaffold = Blocks.SCAFFOLDING.defaultBlockState().setValue(ScaffoldingBlock.DISTANCE, 0);
        for (int y = ground; y < landing.getY(); y++) {
            var cell = landing.atY(y);
            if (!level.isEmptyBlock(cell)) break;
            level.setBlock(cell, scaffold, Block.UPDATE_ALL);
        }
    }

    static BlockPos home(ServerLevel level) {
        var deck = Dock.get(level).deck;
        if (deck == null) return OriginHome.surfaceLanding(level, level.getSharedSpawnPos());
        var cabin = cabinSpawn(level, deck);
        return cabin != null ? cabin : OriginHome.surfaceLanding(level, deck.west(16));
    }

    static BlockPos cabinSpawn(BlockGetter level, BlockPos deck) {
        // The stored deck is also the placement anchor for ships built before cabin spawns.
        var start = deck.subtract(DECK);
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
        private BlockPos deck;

        static Dock get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(tag -> {
                var dock = new Dock();
                if (tag.contains("deck")) dock.deck = BlockPos.of(tag.getLong("deck"));
                return dock;
            }, Dock::new, "auram_dune_airship");
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            if (deck != null) tag.putLong("deck", deck.asLong());
            return tag;
        }
    }
}
