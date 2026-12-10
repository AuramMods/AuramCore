package art.arcane.auram.phantom;

import art.arcane.auram.Auram;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerSpawnPhantomsEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class PhantomSpawns {
    private static final Set<ResourceLocation> DIMENSIONS = Set.of(Level.END.location(),
            new ResourceLocation("midnight", "the_midnight"),
            new ResourceLocation("twilightforest", "twilight_forest"));

    private PhantomSpawns() {}

    @SubscribeEvent
    public static void disableInsomniaSpawns(PlayerSpawnPhantomsEvent event) {
        event.setResult(Event.Result.DENY);
    }

    // Modded biomes also put phantoms in their ground-spawn tables. Only the
    // airborne flock spawner below should supply natural phantoms.
    @SubscribeEvent
    public static void disableBiomeSpawns(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getEntityType() == EntityType.PHANTOM && (event.getSpawnType() == MobSpawnType.NATURAL
                || event.getSpawnType() == MobSpawnType.CHUNK_GENERATION)) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void spawnFlocks(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || level.getGameTime() % 1200 != 0 || !DIMENSIONS.contains(level.dimension().location())
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;

        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && level.random.nextInt(3) == 0) {
                trySpawnFlock(level, player);
            }
        }
    }

    private static void trySpawnFlock(ServerLevel level, ServerPlayer player) {
        RandomSource random = level.random;
        double angle = random.nextDouble() * 2 * Math.PI;
        int distance = 48 + random.nextInt(33);
        BlockPos center = BlockPos.containing(player.getX() + Math.cos(angle) * distance,
                player.getY(), player.getZ() + Math.sin(angle) * distance);
        if (!level.isPositionEntityTicking(center)) return;

        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, center.getX(), center.getZ());
        if (surface <= level.getMinBuildHeight()) return;
        center = center.atY(surface + 12 + random.nextInt(13));
        if (player.distanceToSqr(center.getX() + 0.5, center.getY(), center.getZ() + 0.5) > 112 * 112
                || !level.getEntitiesOfClass(Phantom.class, new AABB(center).inflate(96)).isEmpty()) return;

        int count = 1 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            BlockPos pos = center.offset(random.nextInt(9) - 4, random.nextInt(3), random.nextInt(9) - 4);
            if (!level.isPositionEntityTicking(pos) || level.isOutsideBuildHeight(pos)
                    || !level.getWorldBorder().isWithinBounds(pos) || !level.canSeeSky(pos)
                    || level.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 24)) continue;

            Phantom phantom = EntityType.PHANTOM.create(level);
            if (phantom == null) continue;
            phantom.moveTo(pos, random.nextFloat() * 360.0F, 0.0F);
            if (!level.noCollision(phantom) || !ForgeEventFactory.checkSpawnPosition(phantom, level, MobSpawnType.NATURAL)) continue;
            ForgeEventFactory.onFinalizeSpawn(phantom, level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null, null);
            level.addFreshEntityWithPassengers(phantom);
        }
    }
}
