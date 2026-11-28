package art.arcane.auram.weather;

/** Deterministic weather targets. Space is measured in chunks and weather time in seconds. */
final class WeatherModel {
    private final long humiditySeed;
    private final long pressureSeed;
    private final long windSeed;
    private final long gustSeed;

    record Climate(float downfall, float warm, float wetFraction) {}
    record Sample(float humidity, float pressure, float windX, float windZ) {
        float precipitation() {
            return WeatherModel.precipitation(humidity, pressure);
        }

        Sample withAnomaly(float humidityChange, float pressureChange, float windXChange, float windZChange) {
            float x = windX + windXChange;
            float z = windZ + windZChange;
            float magnitude = (float) Math.sqrt(x * x + z * z);
            float limiter = magnitude > 1 ? 1 / magnitude : 1;
            return new Sample(unit(humidity + humidityChange), unit(pressure + pressureChange), x * limiter, z * limiter);
        }

        Sample chase(Sample target, float alpha) {
            return new Sample(mix(humidity, target.humidity, alpha), mix(pressure, target.pressure, alpha),
                    mix(windX, target.windX, alpha), mix(windZ, target.windZ, alpha));
        }
    }

    WeatherModel(long dimensionSeed) {
        humiditySeed = hash(dimensionSeed ^ 0x208787cd310c139aL);
        pressureSeed = hash(dimensionSeed ^ 0x417469a353a12e06L);
        windSeed = hash(dimensionSeed ^ 0x66a1b1a09b6999aeL);
        gustSeed = hash(dimensionSeed ^ 0x3135354d31b34e8fL);
    }

    Sample sample(int chunkX, int chunkZ, long dayTime, double weatherSeconds, Climate climate) {
        double x = chunkX + 0.5;
        double z = chunkZ + 0.5;
        // 8000 is early afternoon and 20000 is late evening.
        double day = (Math.floorMod(dayTime, 24000L) - 8000.0) * (Math.PI / 12000.0);
        float evening = (float) ((1 - Math.cos(day)) * 0.5);
        float humidityNoise = noise(humiditySeed, x / 27 + weatherSeconds / 1080, z / 27 - weatherSeconds / 1450);
        float downfall = unit(climate.downfall);
        float wetness = unit(climate.wetFraction);
        float lower = mix(0.025f, 0.30f, downfall);
        float upper = mix(0.15f, 0.99f, (float) Math.sqrt(downfall) * wetness);
        lower = Math.min(lower, upper);
        float humidity = mix(lower, upper, unit(0.28f + 0.47f * evening
                + (humidityNoise - 0.5f) * mix(0.25f, 0.64f, downfall)));

        double px = x / 45 + weatherSeconds / 1900;
        double pz = z / 45 + weatherSeconds / 2600;
        float pressureBase = noise(pressureSeed, px, pz);
        float pressureFine = noise(pressureSeed ^ 0x581b7a3bL, px * 2.5, pz * 2.5);
        float pressure = unit((mix(pressureBase, pressureFine, 0.17f) - 0.5f) * 1.5f + 0.49f);

        double wx = x / 48 + weatherSeconds / 680;
        double wz = z / 48 - weatherSeconds / 1050;
        float curlX = (ridge(wx, wz + 0.035) - ridge(wx, wz - 0.035)) * 4.7f;
        float curlZ = (ridge(wx - 0.035, wz) - ridge(wx + 0.035, wz)) * 4.7f;
        float gustBand = noise(gustSeed, wx * 3.2, wz * 3.2);
        float gust = unit((gustBand - 0.53f) * 4)
                * noise(gustSeed ^ 0x364a27c1L, wx * 2 + weatherSeconds / 31, wz * 2 - weatherSeconds / 48);
        float scale = 0.63f + gust * 1.5f;
        return new Sample(humidity, pressure, curlX * scale, curlZ * scale).withAnomaly(0, 0, 0, 0);
    }

    private float ridge(double x, double z) {
        double warpedX = x + 1.1 * (noise(windSeed, x * 0.78, z * 0.78) - 0.5);
        double warpedZ = z + 1.1 * (noise(windSeed ^ 0x34df2fb4L, x * 0.78, z * 0.78) - 0.5);
        double phase = noise(windSeed ^ 0x234a532cL, warpedX, warpedZ) * (Math.PI * 3.75);
        return (float) (Math.cos(phase) * 0.5 + 0.5);
    }

    static float precipitation(float humidity, float pressure) {
        float moisture = humidity * (1 - pressure);
        return unit((moisture * moisture - 0.25f) / 0.75f);
    }

    static float alpha(double chasePerSecond, long intervalMillis) {
        return (float) -Math.expm1(Math.log1p(-chasePerSecond) * intervalMillis / 1000);
    }

    private static float noise(long seed, double x, double z) {
        int xi = (int) Math.floor(x);
        int zi = (int) Math.floor(z);
        float fx = fade((float) (x - xi));
        float fz = fade((float) (z - zi));
        return mix(mix(lattice(seed, xi, zi), lattice(seed, xi + 1, zi), fx),
                mix(lattice(seed, xi, zi + 1), lattice(seed, xi + 1, zi + 1), fx), fz);
    }

    private static float lattice(long seed, int x, int z) {
        return (hash(seed ^ (0x9e3779b97f4a7c15L * x) ^ (0x94d049bb133111ebL * z)) >>> 40) * 0x1.0p-24f;
    }

    private static long hash(long value) {
        value = (value ^ value >>> 30) * 0xbf58476d1ce4e5b9L;
        value = (value ^ value >>> 27) * 0x94d049bb133111ebL;
        return value ^ value >>> 31;
    }

    private static float fade(float value) {
        return value * value * value * (value * (value * 6 - 15) + 10);
    }

    private static float mix(float first, float second, float weight) {
        return first + (second - first) * weight;
    }

    private static float unit(float value) {
        return Math.max(0, Math.min(value, 1));
    }
}
