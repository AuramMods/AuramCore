package art.arcane.auram.weather;

import art.arcane.auram.compat.nomadictents.TentDimensions;
import art.arcane.auram.Auram;
import art.arcane.auram.compat.nuclear.NuclearcraftWeather;
import art.arcane.auram.compat.thaumcraft.ThaumcraftFlux;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class OverworldWeather {
    private static final int FLUX_REFRESH_RADIUS = 4;
    private static final int FLUX_REFRESH_TICKS = 5;
    private static volatile Session active;
    private static volatile Session activeAtum;
    private static final Map<ServerLevel, Session> PASSIVE_SESSIONS = new ConcurrentHashMap<>();

    private record Session(ServerLevel level, WeatherSimulation simulation, WeatherStreaming streaming,
                           List<OwnedAnomaly> anomalies, WeatherSpeed speed) {}
    private record OwnedAnomaly(UUID player, WeatherAnomaly anomaly) {}

    private OverworldWeather() {}

    @SubscribeEvent
    public static void onServerStarting(ServerAboutToStartEvent event) {
        WeatherSettings.start(event.getServer());
    }

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || TentDimensions.isTent(level)) return;
        var root = level.getServer().getWorldPath(LevelResource.ROOT);
        if (level.dimension().equals(WeatherNetwork.ATUM)) {
            var path = root.resolve("auram-weather").resolve("atum");
            activeAtum = new Session(level, new WeatherSimulation(path, level.getSeed() ^ 0x3b21a943ec270f72L,
                    null, WeatherSimulation.Mode.ATUM),
                    new WeatherStreaming(), new ArrayList<>(), WeatherSpeed.NORMAL);
        } else if (level.dimension() == Level.OVERWORLD) {
            var path = root.resolve("auram-weather").resolve("overworld");
            Map<ResourceLocation, WeatherClimate.BiomeSurface> climate = new HashMap<>();
            if (ModList.get().isLoaded("voxy")) {
                for (var biome : level.registryAccess().registryOrThrow(Registries.BIOME).holders().toList()) {
                    climate.put(biome.key().location(), WeatherClimate.BiomeSurface.from(biome));
                }
            }
            VoxyWeatherBaseline voxy = climate.isEmpty() ? null : VoxyWeatherBaseline.discover(
                    root.resolve("voxy-server").resolve("lod.sqlite"), level.getMinBuildHeight(),
                    level.getMaxBuildHeight(), Map.copyOf(climate));
            active = new Session(level, new WeatherSimulation(path, level.getSeed() ^ 0x1d5aedbbcf12af1dL, voxy),
                    new WeatherStreaming(), new ArrayList<>(), WeatherSpeed.NORMAL);
        } else if (ModList.get().isLoaded("thaumaturge") || ModList.get().isLoaded("nuclearcraft")) {
            PASSIVE_SESSIONS.computeIfAbsent(level, ignored -> {
                var path = DimensionType.getStorageFolder(level.dimension(), root.resolve("auram-weather").resolve("flux"));
                long seed = level.getSeed() ^ (long) level.dimension().location().hashCode();
                return new Session(level, new WeatherSimulation(path, seed, null, WeatherSimulation.Mode.FLUX_ONLY),
                        new WeatherStreaming(), new ArrayList<>(), WeatherSpeed.NORMAL);
            });
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var config = WeatherSettings.forServer(event.getServer());
        if (config == null) return;
        tick(active, event.getServer(), config);
        tick(activeAtum, event.getServer(), config);
        for (var session : PASSIVE_SESSIONS.values()) tick(session, event.getServer(), config);
    }

    private static void tick(Session session, MinecraftServer server, WeatherSettings config) {
        if (session == null || session.level.getServer() != server) return;
        var level = session.level;
        var centers = level.players().stream().map(player -> player.chunkPosition())
                .map(pos -> new WeatherSweep.Center(pos.x, pos.z)).toList();
        session.anomalies.removeIf(entry -> entry.anomaly.expiresAt() <= level.getGameTime());
        var anomalies = session.anomalies.stream().map(OwnedAnomaly::anomaly).toList();
        boolean enabled = config.enabled();
        int radius = config.radius();
        int interval = config.intervalMillis();
        double harmfulRate = enabled && !centers.isEmpty() && ModList.get().isLoaded("nuclearcraft")
                ? NuclearcraftWeather.minimumHarmfulRate() : 0;
        session.simulation.input(new WeatherSimulation.Input(centers, level.getDayTime(), level.getGameTime(),
                radius, interval, config.chase(), enabled, anomalies, session.speed, harmfulRate));
        if (enabled) {
            if (!centers.isEmpty() && level.getGameTime() % FLUX_REFRESH_TICKS == 0
                    && ModList.get().isLoaded("thaumaturge")) {
                refreshNearbyFlux(session);
            }
            int streamInterval = session.speed.intervalMillis(interval, System.nanoTime());
            session.streaming.tick(level.players(), session.simulation, radius, streamInterval, level.dimension());
        } else {
            session.streaming.reset(level.players(), level.dimension());
        }
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            capture(level, chunk);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAtmosphericChunkLoad(ChunkEvent.Load event) {
        captureAtmosphere(event, true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAtmosphericChunkUnload(ChunkEvent.Unload event) {
        captureAtmosphere(event, false);
    }

    private static void captureAtmosphere(ChunkEvent event, boolean loaded) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getChunk() instanceof LevelChunk chunk)) return;
        Session session = atmosphericSessionFor(level);
        if (session == null || session.level != level) return;
        if (ModList.get().isLoaded("thaumaturge")) captureFlux(session, chunk);
        if (ModList.get().isLoaded("nuclearcraft")) NuclearcraftWeather.capture(level, chunk.getPos(), loaded);
    }

    public static void captureRadiation(ServerLevel level, ChunkPos pos, double rate, boolean loaded) {
        Session session = atmosphericSessionFor(level);
        if (session != null && session.level == level) session.simulation.captureRadiation(pos.x, pos.z, rate, loaded);
    }

    public static double transportedRadiation(ServerLevel level, BlockPos pos) {
        Session session = atmosphericSessionFor(level);
        if (!sessionEnabled(session, level)) return 0;
        return session.simulation.radiationSnapshot().rate(WeatherSweep.key(pos.getX() >> 4, pos.getZ() >> 4));
    }

    private static void refreshNearbyFlux(Session session) {
        var level = session.level;
        int width = 2 * FLUX_REFRESH_RADIUS + 1;
        int row = Math.floorMod(level.getGameTime() / FLUX_REFRESH_TICKS, width) - FLUX_REFRESH_RADIUS;
        // Read one strip of already-loaded chunks per player. Storage and falloff stay on the weather thread.
        var source = level.getChunkSource();
        for (var player : level.players()) {
            var center = player.chunkPosition();
            int z = center.z + row;
            for (int x = center.x - FLUX_REFRESH_RADIUS; x <= center.x + FLUX_REFRESH_RADIUS; x++) {
                LevelChunk chunk = source.getChunkNow(x, z);
                if (chunk != null) captureFlux(session, chunk);
            }
        }
    }

    private static void captureFlux(Session session, LevelChunk chunk) {
        float intensity = ThaumcraftFlux.capture(session.level, chunk);
        if (Float.isFinite(intensity)) {
            var pos = chunk.getPos();
            session.simulation.captureFlux(pos.x, pos.z, intensity);
        }
    }

    public static void capture(ServerLevel level, ChunkAccess chunk) {
        Session session = active;
        if (session != null && session.level == level) {
            var pos = chunk.getPos();
            session.simulation.capture(pos.x, pos.z, WeatherClimate.capture(chunk));
        }
    }

    public static boolean enabled(Level level) {
        Session session = active;
        if (session == null || session.level != level) {
            return false;
        }
        var settings = WeatherSettings.forServer(session.level.getServer());
        return settings != null && settings.enabled();
    }

    /** Local multiplier relative to peak stock production, or UNAVAILABLE outside the weather field. */
    public static float windPower(Level level, BlockPos position) {
        Session session = sessionFor(level);
        if (session == null || session.level != level) {
            return WindPower.UNAVAILABLE;
        }
        var settings = WeatherSettings.forServer(session.level.getServer());
        if (settings == null || !settings.enabled()) {
            return WindPower.UNAVAILABLE;
        }
        return session.simulation.windPower(position.getX() >> 4, position.getZ() >> 4,
                level.getGameTime(), session.speed);
    }

    static WeatherSimulation.Cell cell(ServerLevel level, int x, int z) {
        Session session = active;
        return session != null && session.level == level ? session.simulation.cell(x, z) : null;
    }

    public static boolean precipitating(ServerLevel level, ChunkPos position) {
        WeatherSimulation.Cell cell = cell(level, position.x, position.z);
        return cell != null && countsAsVanillaPrecipitation(cell.precipitation());
    }

    public static boolean precipitating(ServerLevel level, BlockPos position) {
        WeatherSimulation.Cell cell = cell(level, position.getX() >> 4, position.getZ() >> 4);
        return cell != null && countsAsVanillaPrecipitation(cell.precipitation());
    }

    public static boolean countsAsVanillaPrecipitation(float precipitation) {
        return precipitation > 0.25f;
    }

    public static boolean storm(ServerLevel level, ChunkPos position) {
        WeatherSimulation.Cell cell = cell(level, position.x, position.z);
        if (cell == null || cell.precipitation() < 0.33f) {
            return false;
        }
        var sample = cell.sample();
        return sample.humidity() > 0.72f && sample.pressure() < 0.30f
                && sample.windX() * sample.windX() + sample.windZ() * sample.windZ() >= 0.16f;
    }

    private static Session sessionFor(Level level) {
        return level.dimension().equals(WeatherNetwork.ATUM) ? activeAtum : active;
    }

    private static Session atmosphericSessionFor(ServerLevel level) {
        return level.dimension().equals(Level.OVERWORLD) || level.dimension().equals(WeatherNetwork.ATUM)
                ? sessionFor(level) : PASSIVE_SESSIONS.get(level);
    }

    private static boolean sessionEnabled(Session session, ServerLevel level) {
        if (session == null || session.level != level) return false;
        var settings = WeatherSettings.forServer(level.getServer());
        return settings != null && settings.enabled();
    }

    static boolean setSpeed(ServerLevel level, float multiplier, int seconds) {
        Session session = sessionFor(level);
        if (!sessionEnabled(session, level)) return false;
        var speed = session.speed.change(multiplier, seconds, System.nanoTime());
        var updated = new Session(session.level, session.simulation, session.streaming, session.anomalies, speed);
        if (session == activeAtum) activeAtum = updated;
        else active = updated;
        return true;
    }

    static boolean addAnomaly(ServerPlayer player, WeatherAnomaly anomaly) {
        Session session = sessionFor(player.serverLevel());
        if (!sessionEnabled(session, player.serverLevel()) || session.anomalies.size() >= 128) {
            return false;
        }
        return session.anomalies.add(new OwnedAnomaly(player.getUUID(), anomaly));
    }

    static int clearAnomalies(ServerPlayer player) {
        Session session = sessionFor(player.serverLevel());
        if (session == null || session.level != player.serverLevel()) {
            return 0;
        }
        int previous = session.anomalies.size();
        session.anomalies.removeIf(entry -> entry.player.equals(player.getUUID()));
        return previous - session.anomalies.size();
    }

    /** Read an independent field by chunk coordinate. Complete callbacks run on the weather worker. */
    public static CompletableFuture<Float> readField(ServerLevel level, ResourceLocation field,
                                                      int chunkX, int chunkZ, float resting) {
        Session session = active;
        if (session == null || session.level != level) {
            return CompletableFuture.failedFuture(new IllegalStateException("Overworld weather storage is unavailable"));
        }
        return session.simulation.readField("field/" + field, chunkX, chunkZ, resting);
    }

    /** Writing the resting value removes the entry. No terrain or chunk access is performed. */
    public static CompletableFuture<Void> writeField(ServerLevel level, ResourceLocation field,
                                                      int chunkX, int chunkZ, float value, float resting) {
        if (!Float.isFinite(value) || !Float.isFinite(resting)) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Weather field values must be finite"));
        }
        Session session = active;
        if (session == null || session.level != level) {
            return CompletableFuture.failedFuture(new IllegalStateException("Overworld weather storage is unavailable"));
        }
        return session.simulation.writeField("field/" + field, chunkX, chunkZ, value, resting);
    }

    public static String debugLine(MinecraftServer server, boolean atum) {
        Session session = atum ? activeAtum : active;
        if (server == null || session == null || session.level.getServer() != server) {
            return null;
        }
        var stats = session.simulation.stats();
        return stats == null ? null : (atum ? "Atum " : "") + stats.debugLine();
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Session session = PASSIVE_SESSIONS.remove(level);
            if (session != null) session.simulation.close();
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        WeatherSettings.stop(event.getServer());
        Session session = active;
        if (session != null && session.level.getServer() == event.getServer()) {
            active = null;
            session.simulation.close();
        }
        session = activeAtum;
        if (session != null && session.level.getServer() == event.getServer()) {
            activeAtum = null;
            session.simulation.close();
        }
        PASSIVE_SESSIONS.forEach((level, passive) -> {
            if (level.getServer() == event.getServer() && PASSIVE_SESSIONS.remove(level, passive)) passive.simulation.close();
        });
    }
}
