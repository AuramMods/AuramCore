package art.arcane.auram.weather;

import net.minecraft.core.QuartPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

record WeatherClimate(long a, long b, long c, long d) {
    static final String FIRST_SAMPLE = "auram:climate_nw";
    private static final String B = "auram:climate_sw";
    private static final String C = "auram:climate_ne";
    private static final String D = "auram:climate_se";

    static WeatherClimate capture(ChunkAccess column) {
        return new WeatherClimate(sample(column, 4, 4), sample(column, 4, 12),
                sample(column, 12, 4), sample(column, 12, 12));
    }

    private static long sample(ChunkAccess column, int x, int z) {
        // Surface height and quart biome come from this column, even before it can be looked up by the level.
        int y = column.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        var climate = column.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z))
                .value().getModifiedClimateSettings();
        return pack(y, climate.downfall(), climate.temperature(), climate.hasPrecipitation());
    }

    static long pack(int y, float downfall, float temperature, boolean wet) {
        long packedDownfall = Math.round(Math.max(0, Math.min(1, downfall)) * 65535);
        long packedTemperature = Math.round(Math.max(-32, Math.min(31.999f, temperature)) * 1024) & 0xffff;
        return 1L << 49 | (wet ? 1L << 48 : 0) | packedTemperature << 32 | packedDownfall << 16 | (y & 0xffffL);
    }

    static WeatherClimate load(WeatherRegionStore.Region region, int slot) {
        long first = region.get(FIRST_SAMPLE, slot, 0);
        return first == 0 ? null : new WeatherClimate(first, region.get(B, slot, 0),
                region.get(C, slot, 0), region.get(D, slot, 0));
    }

    void save(WeatherRegionStore.Region region, int slot) {
        region.put(FIRST_SAMPLE, slot, a, 0);
        region.put(B, slot, b, 0);
        region.put(C, slot, c, 0);
        region.put(D, slot, d, 0);
    }

    WeatherModel.Climate average() {
        return new WeatherModel.Climate((downfall(a) + downfall(b) + downfall(c) + downfall(d)) * 0.25f,
                (temperature(a) + temperature(b) + temperature(c) + temperature(d)) * 0.25f,
                (wet(a) + wet(b) + wet(c) + wet(d)) * 0.25f);
    }

    private static float downfall(long sample) {
        return ((sample >>> 16) & 0xffff) / 65535f;
    }

    private static float temperature(long sample) {
        int height = (short) sample;
        return (short) (sample >>> 32) / 1024f - Math.max(0, height - 80) * 0.00125f;
    }

    private static int wet(long sample) {
        return (int) (sample >>> 48) & 1;
    }
}
