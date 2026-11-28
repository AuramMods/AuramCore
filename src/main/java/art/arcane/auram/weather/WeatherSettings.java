package art.arcane.auram.weather;

import art.arcane.auram.Auram;
import art.arcane.auram.AuramConfig;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;

import java.nio.file.Path;

record WeatherSettings(boolean enabled, int radius, int intervalMillis, double chase) {
    private static volatile WorldSettings world;

    private record WorldSettings(MinecraftServer server, Path file, WeatherSettings settings) {}

    static void start(MinecraftServer server) {
        var config = AuramConfig.SERVER;
        var settings = new WeatherSettings(config.weatherEnabled.get(), config.weatherRadius.get(),
                config.weatherIntervalMillis.get(), config.weatherChasePercent.get() / 100.0);
        var file = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                .resolve("serverconfig").resolve("auram-server.toml").toAbsolutePath().normalize();
        world = new WorldSettings(server, file, settings);
    }

    static WeatherSettings forServer(MinecraftServer server) {
        WorldSettings current = world;
        return current != null && current.server == server ? current.settings : null;
    }

    static void stop(MinecraftServer server) {
        WorldSettings current = world;
        if (current != null && current.server == server) {
            world = null;
        }
    }

    @Mod.EventBusSubscriber(modid = Auram.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ConfigEvents {
        private ConfigEvents() {}

        @SubscribeEvent
        public static void reload(ModConfigEvent.Reloading event) {
            WorldSettings current = world;
            var config = event.getConfig();
            if (current == null || config.getSpec() != AuramConfig.SERVER_SPEC
                    || !(config.getConfigData() instanceof CommentedFileConfig data)
                    || !current.file.equals(data.getNioPath().toAbsolutePath().normalize())) {
                return;
            }
            // Forge can replace its shared config with in-memory defaults during local login.
            // The weather server retains its own snapshot of the world's file-backed settings.
            int radius = data.getInt("weather.radius");
            int interval = data.getInt("weather.intervalMillis");
            int chasePercent = data.getInt("weather.chasePercent");
            boolean enabled = Boolean.TRUE.equals(data.get("weather.enabled"));
            if (world == current) {
                world = new WorldSettings(current.server, current.file,
                        new WeatherSettings(enabled, radius, interval, chasePercent / 100.0));
            }
        }
    }
}
