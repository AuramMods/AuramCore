package art.arcane.auram.util;

import art.arcane.auram.AuramConfig;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/**
 * Worldgen optimizations read on hot worker paths. Each value mirrors the common config and can be
 * forced with {@code -Dauram.worldgen.<key>=true|false} for A/B measurements.
 */
public final class WorldgenToggles {
    public static volatile boolean reuseTerrainNoise = initial("reuseTerrainNoise");
    public static volatile boolean reuseChunkNoise = initial("reuseChunkNoise");
    public static volatile boolean prefilterStructureBiomes = initial("prefilterStructureBiomes");
    public static volatile boolean parallelWorldgen = initial("parallelWorldgen");
    public static volatile boolean surfaceBiomeCache = initial("surfaceBiomeCache");
    public static volatile boolean protoChunkBounds = initial("protoChunkBounds");
    public static volatile boolean directLayerScan = initial("directLayerScan");
    public static volatile boolean reuseRouterWrappers = initial("reuseRouterWrappers");

    private WorldgenToggles() {}

    public static void onConfig(ModConfigEvent event) {
        if (event.getConfig().getSpec() != AuramConfig.COMMON_SPEC) return;
        reuseTerrainNoise = resolve("reuseTerrainNoise", AuramConfig.COMMON.reuseTerrainNoise);
        reuseChunkNoise = resolve("reuseChunkNoise", AuramConfig.COMMON.reuseChunkNoise);
        prefilterStructureBiomes = resolve("prefilterStructureBiomes", AuramConfig.COMMON.prefilterStructureBiomes);
        parallelWorldgen = resolve("parallelWorldgen", AuramConfig.COMMON.parallelWorldgen);
        surfaceBiomeCache = resolve("surfaceBiomeCache", AuramConfig.COMMON.surfaceBiomeCache);
        protoChunkBounds = resolve("protoChunkBounds", AuramConfig.COMMON.protoChunkBounds);
        directLayerScan = resolve("directLayerScan", AuramConfig.COMMON.directLayerScan);
        reuseRouterWrappers = resolve("reuseRouterWrappers", AuramConfig.COMMON.reuseRouterWrappers);
    }

    private static boolean initial(String key) {
        String forced = System.getProperty("auram.worldgen." + key);
        return forced == null || Boolean.parseBoolean(forced);
    }

    private static boolean resolve(String key, ForgeConfigSpec.BooleanValue value) {
        String forced = System.getProperty("auram.worldgen." + key);
        return forced != null ? Boolean.parseBoolean(forced) : value.get();
    }
}
