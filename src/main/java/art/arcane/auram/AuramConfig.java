package art.arcane.auram;

import art.arcane.auram.map.AtlasConfig;
import art.arcane.auramterrain.util.WorldgenToggles;
import art.arcane.auramchaos.ChaosConfig;
import art.arcane.aurameconomy.EconomyConfig;
import art.arcane.auram.weather.WeatherConfig;
import net.minecraftforge.common.ForgeConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

public class AuramConfig {
    public static final Common COMMON;
    public static final ForgeConfigSpec COMMON_SPEC;
    private static final Pair<Server, ForgeConfigSpec> SERVER_CONFIG =
            new ForgeConfigSpec.Builder().configure(Server::new);
    public static final Server SERVER = SERVER_CONFIG.getLeft();
    public static final ForgeConfigSpec SERVER_SPEC = SERVER_CONFIG.getRight();

    static {
        final Pair<Common, ForgeConfigSpec> specPair = new ForgeConfigSpec.Builder().configure(Common::new);
        COMMON_SPEC = specPair.getRight();
        COMMON = specPair.getLeft();
    }

    public static final class Server {
        public final WeatherConfig.Server weather;

        private Server(ForgeConfigSpec.Builder builder) {
            EconomyConfig.define(builder);
            AtlasConfig.define(builder);
            weather = new WeatherConfig.Server(builder);
        }
    }

    public static class Common {
        public final WorldgenToggles.Config worldgen;

        public Common(ForgeConfigSpec.Builder builder) {
            worldgen = new WorldgenToggles.Config(builder);
            ChaosConfig.define(builder);
        }
    }
}
