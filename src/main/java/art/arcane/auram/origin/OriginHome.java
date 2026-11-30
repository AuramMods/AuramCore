package art.arcane.auram.origin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

public final class OriginHome {
    private static final ResourceKey<Level> TWILIGHT = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath("twilightforest", "twilight_forest"));
    private static final String HOME = "Home";

    private OriginHome() {}

    static ServerLevel twilight(MinecraftServer server) {
        return server.getLevel(TWILIGHT);
    }

    static BlockPos surfaceLanding(ServerLevel level, BlockPos center) {
        for (var column : BlockPos.spiralAround(center, 16, Direction.EAST, Direction.SOUTH)) {
            if (!level.getWorldBorder().isWithinBounds(column)) continue;
            var pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (level.isOutsideBuildHeight(pos.above())) continue;
            if (safeGround(level, pos)) return pos;
        }
        return null;
    }

    static boolean safeGround(ServerLevel level, BlockPos pos) {
        if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) return false;
        var ground = pos.below();
        var floor = level.getBlockState(ground);
        return !floor.is(Blocks.BEDROCK) && !(floor.getBlock() instanceof FallingBlock)
                && !hazard(floor) && floor.isFaceSturdy(level, ground, Direction.UP);
    }

    static boolean hazard(BlockState state) {
        return !state.getFluidState().isEmpty() || state.is(BlockTags.FIRE) || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.CACTUS) || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE);
    }

    static void remember(ServerPlayer player, BlockPos position, float angle) {
        var profile = OriginApi.profile(player);
        profile.putLong(HOME, position.asLong());
        OriginApi.save(player, profile);
        player.setRespawnPosition(player.level().dimension(), position, angle, true, false);
    }

    private static ServerLevel level(MinecraftServer server, ResourceLocation origin) {
        if (OriginApi.KITCHEN_SINK.equals(origin) || OriginApi.ARISTOCRAT.equals(origin)) return server.overworld();
        if (OriginApi.DUNE.equals(origin)) return DuneAirship.level(server);
        var spawn = OriginSpawn.forOrigin(origin);
        if (spawn != null) return spawn.level(server);
        if (OriginApi.ARCANE.equals(origin)) return twilight(server);
        return null;
    }

    /** Restore the origin's spawn before vanilla constructs the replacement player. */
    public static void prepareDeathRespawn(ServerPlayer player) {
        if (OriginReset.pending(player)) return;
        var origin = OriginApi.currentOrigin(player).orElse(null);
        var level = level(player.server, origin);
        if (level == null) return;
        if (OriginApi.DUNE.equals(origin)) {
            DuneAirship.restoreRespawn(player);
            return;
        }

        var dimension = level.dimension();
        var current = player.getRespawnPosition();
        var profile = OriginApi.profile(player);
        boolean aristocrat = OriginApi.ARISTOCRAT.equals(origin);
        boolean usesHome = OriginApi.UMBRAL.equals(origin) && profile.contains(HOME, Tag.TAG_LONG);
        if (dimension.equals(player.getRespawnDimension()) && current != null
                && (!usesHome || current.asLong() == profile.getLong(HOME))
                && (Level.OVERWORLD.equals(dimension) && !aristocrat || canRespawn(player, level, current))) return;
        BlockPos spawn = Level.OVERWORLD.equals(dimension) && !aristocrat ? null : fallbackPosition(player, origin, level);
        player.setRespawnPosition(dimension, spawn, level.getSharedSpawnAngle(), spawn != null, false);
    }

    private static boolean canRespawn(ServerPlayer player, ServerLevel level, BlockPos position) {
        // Use vanilla's no-consumption check so a respawn anchor is only charged by the actual respawn.
        return (!player.isRespawnForced() || safeGround(level, position)) && Player.findRespawnPositionAndUseSpawnBlock(
                level, position, player.getRespawnAngle(), player.isRespawnForced(), true).isPresent();
    }

    private static BlockPos fallbackPosition(ServerPlayer player, ResourceLocation origin, ServerLevel level) {
        var profile = OriginApi.profile(player);
        var center = level.getSharedSpawnPos();
        if (profile.contains(HOME, Tag.TAG_LONG)) center = BlockPos.of(profile.getLong(HOME));
        else {
            var point = profile.getCompound(OriginStart.RETURN);
            if (level.dimension().location().toString().equals(point.getString("Level"))) {
                center = BlockPos.containing(point.getDouble("X"), point.getDouble("Y"), point.getDouble("Z"));
            }
        }
        var spawn = OriginSpawn.forOrigin(origin);
        if (spawn != null) {
            var nearby = spawn.respawnNearby(level, center);
            if (nearby != null || spawn == OriginSpawn.HOLT) return nearby;
        }
        if (OriginApi.ARISTOCRAT.equals(origin)) {
            for (var pos : BlockPos.withinManhattan(center, 8, 4, 8)) {
                if (level.getWorldBorder().isWithinBounds(pos) && !level.isOutsideBuildHeight(pos.above())
                        && safeGround(level, pos)) return pos.immutable();
            }
        }
        return surfaceLanding(level, center);
    }

    /** If vanilla cannot use the player's position, its world-spawn fallback still belongs to the origin. */
    public static ServerLevel deathFallbackLevel(ServerPlayer player) {
        if (OriginReset.pending(player)) return null;
        return level(player.server, OriginApi.currentOrigin(player).orElse(null));
    }
}
