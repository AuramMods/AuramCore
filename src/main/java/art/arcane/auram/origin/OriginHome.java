package art.arcane.auram.origin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

public final class OriginHome {
    private static final ResourceKey<Level> TWILIGHT = OriginSpawn.TWILIGHT.dimension();
    private static final String HOME = "Home";
    private static final Set<ResourceKey<Level>> ORIGIN_WORLDS = Set.of(Level.OVERWORLD, DuneAirship.ATUM,
            TWILIGHT, OriginSpawn.HOLT.dimension(), OriginSpawn.VIGILANT_FOREST.dimension(), OriginSpawn.AETHER.dimension());

    private OriginHome() {}

    static BlockPos surfaceLanding(ServerLevel level, BlockPos center) {
        for (var column : BlockPos.spiralAround(center, 16, Direction.EAST, Direction.SOUTH)) {
            if (!level.getWorldBorder().isWithinBounds(column)) continue;
            var pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (level.isOutsideBuildHeight(pos.above())) continue;
            if (safeGround(level, pos)) return pos;
        }
        return null;
    }

    static boolean safeGround(BlockGetter level, BlockPos pos) {
        if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) return false;
        var ground = pos.below();
        var floor = level.getBlockState(ground);
        return !floor.is(Blocks.BEDROCK) && !floor.is(Blocks.SCAFFOLDING) && !(floor.getBlock() instanceof FallingBlock)
                && !hazard(floor) && floor.isFaceSturdy(level, ground, Direction.UP);
    }

    static boolean canLand(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos.above()) || !level.getWorldBorder().isWithinBounds(pos)
                || !safeGround(level, pos)) return false;
        var target = Vec3.atBottomCenterOf(pos);
        return level.noCollision(player, player.getBoundingBox().move(target.subtract(player.position())));
    }

    static boolean escapeObstruction(ServerPlayer player) {
        if (!player.isInWall()) return false;
        var level = player.serverLevel();
        var chunks = level.getChunkSource();
        for (var pos : BlockPos.withinManhattan(player.blockPosition(), 3, 2, 3)) {
            if (chunks.getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null || !canLand(player, level, pos)) continue;
            var target = Vec3.atBottomCenterOf(pos);
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            player.teleportTo(level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
            return player.position().equals(target);
        }
        return false;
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

    private static ResourceKey<Level> dimension(ResourceLocation origin) {
        if (OriginApi.DUNE.equals(origin)) return DuneAirship.ATUM;
        var spawn = OriginSpawn.forOrigin(origin);
        if (spawn != null) return spawn.dimension();
        return origin != null && OriginApi.definition(origin).isPresent() ? Level.OVERWORLD : null;
    }

    private static ServerLevel level(MinecraftServer server, ResourceLocation origin) {
        var dimension = dimension(origin);
        return dimension == null ? null : server.getLevel(dimension);
    }

    public static boolean lockedOut(ServerPlayer player, ResourceKey<Level> target) {
        var origin = OriginApi.currentOrigin(player).orElse(null);
        var home = dimension(origin);
        if (home == null || home.equals(target) || OriginApi.isOriginTravelUnlocked(player)) return false;
        if (OriginApi.ARCANE.equals(origin) || OriginApi.HELL.equals(origin) || OriginApi.DUNE.equals(origin)
                || OriginApi.UMBRAL.equals(origin) || OriginApi.CLOUD.equals(origin) || OriginApi.ARISTOCRAT.equals(origin)) {
            return !ZeroDimension.key().equals(target) && !"nomadictents".equals(target.location().getNamespace());
        }
        return ORIGIN_WORLDS.contains(target);
    }

    static boolean returnToOrigin(ServerPlayer player) {
        var origin = OriginApi.currentOrigin(player).orElse(null);
        var level = level(player.server, origin);
        if (level == null) return false;
        boolean dune = OriginApi.DUNE.equals(origin);
        var home = dune ? DuneAirship.home(level) : fallbackPosition(player, origin, level);
        if (home == null) home = level.getSharedSpawnPos();
        if (!canLand(player, level, home)) return false;
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.teleportTo(level, home.getX() + 0.5, home.getY(), home.getZ() + 0.5,
                dune ? DuneAirship.DECK_HEADING : level.getSharedSpawnAngle(), 0);
        return player.level() == level;
    }

    /** Restore the origin's spawn before vanilla constructs the replacement player. */
    public static void prepareDeathRespawn(ServerPlayer player) {
        if (OriginReset.pending(player)) return;
        var origin = OriginApi.currentOrigin(player).orElse(null);
        var level = level(player.server, origin);
        if (level == null) return;
        var dimension = level.dimension();
        if (OriginApi.DUNE.equals(origin)) {
            player.setRespawnPosition(dimension, DuneAirship.home(level), DuneAirship.DECK_HEADING, true, false);
            return;
        }
        var current = player.getRespawnPosition();
        var profile = OriginApi.profile(player);
        boolean aristocrat = OriginApi.ARISTOCRAT.equals(origin);
        boolean usesHome = OriginApi.UMBRAL.equals(origin) && profile.contains(HOME, Tag.TAG_LONG);
        if (dimension.equals(player.getRespawnDimension()) && current != null
                && (!usesHome || current.asLong() == profile.getLong(HOME))
                && (Level.OVERWORLD.equals(dimension) && !aristocrat || canRespawn(player, level, current))
                && (!OriginApi.ARCANE.equals(origin) || !player.isRespawnForced()
                    || OriginSpawn.TWILIGHT.surfaceGround(level, current))) return;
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
            if (nearby != null || spawn == OriginSpawn.HOLT || spawn == OriginSpawn.TWILIGHT) return nearby;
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
