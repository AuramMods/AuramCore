package art.arcane.auram.weather;

import art.arcane.auram.Auram;
import art.arcane.auram.AuramConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class OverworldWeather {
    private static volatile Session active;

    private record Session(ServerLevel level, WeatherSimulation simulation) {}

    private OverworldWeather() {}

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            var path = level.getServer().getWorldPath(LevelResource.ROOT).resolve("auram-weather").resolve("overworld");
            active = new Session(level, new WeatherSimulation(path, level.getSeed() ^ 0x1d5aedbbcf12af1dL));
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        Session session = active;
        if (event.phase != TickEvent.Phase.END || session == null || session.level.getServer() != event.getServer()) {
            return;
        }
        var level = session.level;
        var config = AuramConfig.SERVER;
        var centers = level.players().stream().map(player -> player.chunkPosition())
                .map(pos -> new WeatherSweep.Center(pos.x, pos.z)).toList();
        session.simulation.input(new WeatherSimulation.Input(centers, level.getDayTime(), level.getGameTime(),
                config.weatherRadius.get(), config.weatherIntervalMillis.get(), config.weatherChasePercent.get() / 100.0,
                config.weatherEnabled.get()));
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            capture(level, chunk);
        }
    }

    public static void capture(ServerLevel level, ChunkAccess chunk) {
        Session session = active;
        if (session != null && session.level == level) {
            var pos = chunk.getPos();
            session.simulation.capture(pos.x, pos.z, WeatherClimate.capture(chunk));
        }
    }

    public static String debugLine(MinecraftServer server) {
        Session session = active;
        if (server == null || session == null || session.level.getServer() != server) {
            return null;
        }
        var stats = session.simulation.stats();
        return stats == null ? null : stats.debugLine();
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        Session session = active;
        if (session != null && session.level.getServer() == event.getServer()) {
            active = null;
            session.simulation.close();
        }
    }
}
