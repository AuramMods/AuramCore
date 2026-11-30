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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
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
    private static final ResourceKey<Level> ATUM =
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
        return level != null && (Dock.get(level).spawn != null || level.getStructureManager().get(TEMPLATE).isPresent());
    }

    static BlockPos stagingPosition(ServerLevel level) {
        var dock = Dock.get(level);
        return dock.spawn != null ? dock.spawn : new ChunkPos(level.getSharedSpawnPos()).getMiddleBlockPosition(0);
    }

    /** The caller holds tickets for the staging chunk and its eight neighbors. */
    static BlockPos prepare(ServerLevel level, ChunkPos staging) {
        var dock = Dock.get(level);
        if (dock.spawn != null) return respawnPosition(level, dock.spawn);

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
        if (!safe(level, deck)) {
            LOGGER.warn("Dune airship template {} has no safe deck at {}", TEMPLATE, deck);
            return null;
        }
        addScaffolding(level, landing, ground);
        dock.spawn = deck;
        dock.setDirty();
        return deck;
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

    static void setRespawn(ServerPlayer player, BlockPos position) {
        player.setRespawnPosition(ATUM, position, DECK_HEADING, true, false);
    }

    /** Resolves the Dune home before vanilla chooses a respawn dimension and sends it to the client. */
    public static void restoreRespawn(ServerPlayer player) {
        if (OriginReset.pending(player) || OriginApi.currentOrigin(player).filter(OriginApi.DUNE::equals).isEmpty()) return;
        var level = level(player.server);
        if (level == null) return;
        var dock = Dock.get(level);
        if (dock.spawn != null) setRespawn(player, respawnPosition(level, dock.spawn));
    }

    static BlockPos home(ServerLevel level) {
        var deck = Dock.get(level).spawn;
        return deck == null ? null : respawnPosition(level, deck);
    }

    private static BlockPos respawnPosition(ServerLevel level, BlockPos deck) {
        if (safe(level, deck)) return deck;
        for (BlockPos pos : BlockPos.withinManhattan(deck, 5, 2, 5)) {
            if (safe(level, pos)) return pos.immutable();
        }
        // If the deck has been dismantled, use the nearby sands in Atum.
        var ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, deck.west(16));
        for (BlockPos column : BlockPos.withinManhattan(ground, 4, 0, 4)) {
            var pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (safe(level, pos)) return pos;
        }
        return level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, ground);
    }

    private static boolean safe(ServerLevel level, BlockPos pos) {
        var feet = level.getBlockState(pos);
        var head = level.getBlockState(pos.above());
        return feet.getBlock().isPossibleToRespawnInThis(feet) && head.getBlock().isPossibleToRespawnInThis(head)
                && feet.getFluidState().isEmpty() && head.getFluidState().isEmpty()
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    private static final class Dock extends SavedData {
        private BlockPos spawn;

        static Dock get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(tag -> {
                var dock = new Dock();
                if (tag.contains("deck")) dock.spawn = BlockPos.of(tag.getLong("deck"));
                return dock;
            }, Dock::new, "auram_dune_airship");
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            if (spawn != null) tag.putLong("deck", spawn.asLong());
            return tag;
        }
    }
}
