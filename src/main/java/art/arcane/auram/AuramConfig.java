package art.arcane.auram;

import art.arcane.auram.map.DimensionMapPolicy;
import art.arcane.auram.weather.WeatherRadarLayer;
import net.minecraftforge.common.ForgeConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

import java.util.List;

public class AuramConfig {
    public static final Common COMMON;
    public static final ForgeConfigSpec COMMON_SPEC;
    private static final Pair<Client, ForgeConfigSpec> CLIENT_CONFIG =
            new ForgeConfigSpec.Builder().configure(Client::new);
    public static final Client CLIENT = CLIENT_CONFIG.getLeft();
    public static final ForgeConfigSpec CLIENT_SPEC = CLIENT_CONFIG.getRight();
    private static final Pair<Server, ForgeConfigSpec> SERVER_CONFIG =
            new ForgeConfigSpec.Builder().configure(Server::new);
    public static final Server SERVER = SERVER_CONFIG.getLeft();
    public static final ForgeConfigSpec SERVER_SPEC = SERVER_CONFIG.getRight();

    static {
        final Pair<Common, ForgeConfigSpec> specPair = new ForgeConfigSpec.Builder().configure(Common::new);
        COMMON_SPEC = specPair.getRight();
        COMMON = specPair.getLeft();
    }

    public static final class Client {
        public final ForgeConfigSpec.EnumValue<WeatherRadarLayer> weatherRadarLayer;

        private Client(ForgeConfigSpec.Builder builder) {
            weatherRadarLayer = builder.comment("Selected weather overlay for the fullscreen map and minimap.")
                    .defineEnum("weatherRadarLayer", WeatherRadarLayer.OFF);
        }
    }

    public static final class Server {
        public final ForgeConfigSpec.BooleanValue backgroundRegionCompression;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> blockedMapDimensions;
        public final ForgeConfigSpec.BooleanValue surfaceMapEnabled;
        public final ForgeConfigSpec.IntValue nearbyTilesPerSecond;
        public final ForgeConfigSpec.DoubleValue backgroundTilesPerSecond;
        public final ForgeConfigSpec.BooleanValue weatherEnabled;
        public final ForgeConfigSpec.IntValue weatherRadius;
        public final ForgeConfigSpec.IntValue weatherIntervalMillis;
        public final ForgeConfigSpec.IntValue weatherChasePercent;

        private Server(ForgeConfigSpec.Builder builder) {
            backgroundRegionCompression = builder.comment(
                            "Use fast packed writes for new terrain regions and recompress cold regions in the background.",
                            "Back up the world before enabling this option.",
                            "Packed regions require AuramCore; disabling this option stops maintenance, not packed reads.",
                            "In singleplayer this also requires Voxy's singleplayerIdleGeneration option.")
                    .define("backgroundRegionCompression", true);
            builder.push("dimensionMaps");
            blockedMapDimensions = builder
                    .comment("Dimensions where maps, new FTB Chunks claims and distant terrain generation are disabled.",
                            "Use namespace:path for one dimension or namespace:* for all its dimensions.",
                            "An empty list disables the Auram dimension restrictions.")
                    .defineListAllowEmpty("blockedDimensions", DimensionMapPolicy.DEFAULT_BLOCKED, DimensionMapPolicy::validRule);
            builder.pop();

            builder.push("surfaceMap");
            surfaceMapEnabled = builder.comment("Build and serve shared surface map tiles.")
                    .define("enabled", true);
            nearbyTilesPerSecond = builder.comment("Per-player tile uploads per second for the visible map.")
                    .defineInRange("nearbyTilesPerSecond", 10, 1, 20);
            backgroundTilesPerSecond = builder.comment("Per-player tile uploads per second outside the visible map.")
                    .defineInRange("backgroundTilesPerSecond", 1.0, 0.05, 20.0);
            builder.pop();

            builder.push("weather");
            weatherEnabled = builder.define("enabled", true);
            weatherRadius = builder.comment("Radius in chunks around each player in the Overworld, Twilight Forest, or Atum.")
                    .defineInRange("radius", 64, 5, 256);
            weatherIntervalMillis = builder.comment("Weather pass deadline and interval, in milliseconds.")
                    .defineInRange("intervalMillis", 1000, 250, 10000);
            weatherChasePercent = builder.comment("Percent of the distance to the target covered per second.")
                    .defineInRange("chasePercent", 15, 1, 100);
            builder.pop();
        }
    }

    public static class Common {
        public final ForgeConfigSpec.ConfigValue<String> llmBaseUrl;
        public final ForgeConfigSpec.ConfigValue<String> llmModel;
        public final ForgeConfigSpec.ConfigValue<String> llmKey;
        public final ForgeConfigSpec.IntValue defaultChaosDifficulty;
        public final ForgeConfigSpec.DoubleValue varianceMultiplier;
        public final ForgeConfigSpec.BooleanValue debugMode;
        public final ForgeConfigSpec.BooleanValue questsUseLLM;
        public final ForgeConfigSpec.IntValue questThreads;
        public final ForgeConfigSpec.BooleanValue reuseTerrainNoise;
        public final ForgeConfigSpec.BooleanValue reuseChunkNoise;
        public final ForgeConfigSpec.BooleanValue prefilterStructureBiomes;
        public final ForgeConfigSpec.BooleanValue parallelWorldgen;
        public final ForgeConfigSpec.BooleanValue surfaceBiomeCache;
        public final ForgeConfigSpec.BooleanValue protoChunkBounds;
        public final ForgeConfigSpec.BooleanValue directLayerScan;
        public final ForgeConfigSpec.BooleanValue reuseRouterWrappers;

        public Common(ForgeConfigSpec.Builder builder) {
            builder.push("Worldgen");
            reuseTerrainNoise = builder
                    .comment("Reuse each worker's mapped terrain samplers for structure height probes instead of rebuilding the noise router per probe.")
                    .define("reuseTerrainNoise", true);
            reuseChunkNoise = builder
                    .comment("Reuse mapped noise samplers across chunks for biomes, terrain fill, surface and carvers.")
                    .define("reuseChunkNoise", true);
            prefilterStructureBiomes = builder
                    .comment("Skip terrain probes for audited structures when no legal biome is present in the chunk.")
                    .define("prefilterStructureBiomes", true);
            parallelWorldgen = builder
                    .comment("Run structure starts, structure references, surface and carvers on the worker pool instead of the single worldgen queue. Features stay serialized.")
                    .define("parallelWorldgen", true);
            surfaceBiomeCache = builder
                    .comment("Skip surface-rule biome dithering only where every possible sampled biome agrees.")
                    .define("surfaceBiomeCache", true);
            protoChunkBounds = builder
                    .comment("Cache the immutable build bounds of server ProtoChunks.")
                    .define("protoChunkBounds", true);
            directLayerScan = builder
                    .comment("Resolve the chunk once per CountOnEveryLayer vertical scan.")
                    .define("directLayerScan", true);
            reuseRouterWrappers = builder
                    .comment("Reuse mapped wrappers by wired router node identity within each NoiseChunk.")
                    .define("reuseRouterWrappers", true);
            builder.pop();

            builder.push("LLM Config");
            llmBaseUrl = builder
                    .comment("Base URL for OpenAI API requests. Change this if using a proxy or custom endpoint. For ollama use 'http://localhost:11434/v1/'. Or for openai use 'https://api.openai.com/v1/'.")
                    .define("llmBaseUrl", "http://localhost:11434/v1/");
            llmModel = builder
                    .comment("The AI model to use for various text generation tasks. It is recommended to use local models!")
                    .define("llmModel", "gpt-oss-20b");
            llmKey = builder
                    .comment("API key for OpenAI requests. Not needed for local models like ollama or llama.cpp.")
                    .define("llmKey", "ollama");
            
            builder.pop();
            
            builder.push("Chaos Generation");
            
            questsUseLLM = builder
                    .comment("If true, quests will use the LLM to help generate quest text and objectives.")
                    .define("questsUseLLM",  false);
            
            questThreads = builder
                    .comment("Number of threads to use for quest generation tasks. Set to 0 to use available processors.")
                    .defineInRange("questThreads", 0, 0, 64);
            
            defaultChaosDifficulty = builder
                    .comment("The default difficulty level (0-100) if none is specified in the command.")
                    .defineInRange("defaultDifficulty", 50, 0, 100);

            varianceMultiplier = builder
                    .comment("Multiplier for how much EMC variance is allowed per difficulty point.")
                    .defineInRange("varianceMultiplier", 1.9, 0.1, 5.0);

            debugMode = builder
                    .comment("Enable verbose logging to console during chaos generation.")
                    .define("debugMode", false);

            builder.pop();
        }
    }
}
