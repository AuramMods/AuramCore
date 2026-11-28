package art.arcane.auram.weather;

/** Deterministic weather targets. Space is measured in chunks and weather time in seconds. */
final class WeatherModel {
    private final long humiditySeed;
    private final long pressureSeed;
    private final long windSeed;
    private final long gustSeed;
    private final long transportSeed;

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

        Sample retainForcing(Sample forced, float humidityChange, float pressureChange, float xChange, float zChange) {
            float windStrength = unit((float) Math.hypot(xChange, zChange));
            return new Sample(mix(humidity, forced.humidity, unit(Math.abs(humidityChange))),
                    mix(pressure, forced.pressure, unit(Math.abs(pressureChange))),
                    mix(windX, forced.windX, windStrength), mix(windZ, forced.windZ, windStrength));
        }
    }

    WeatherModel(long dimensionSeed) {
        humiditySeed = hash(dimensionSeed ^ 0x208787cd310c139aL);
        pressureSeed = hash(dimensionSeed ^ 0x417469a353a12e06L);
        windSeed = hash(dimensionSeed ^ 0x66a1b1a09b6999aeL);
        gustSeed = hash(dimensionSeed ^ 0x3135354d31b34e8fL);
        transportSeed = hash(dimensionSeed ^ 0x243f6a8885a308d3L);
    }

    Sample spread(Sample center, Sample west, Sample east, Sample north, Sample south,
                  int chunkX, int chunkZ, double weatherSeconds, float rate) {
        if (west == null && east == null && north == null && south == null) return center;
        double x = (chunkX + 0.5) / 12;
        double z = (chunkZ + 0.5) / 12;
        float flowNoiseX = noise(transportSeed, x + weatherSeconds / 70, z - weatherSeconds / 103);
        float flowNoiseZ = noise(transportSeed ^ 0x13198a2e03707344L, x - weatherSeconds / 93, z + weatherSeconds / 61);
        float flowX = mix(flowNoiseX * 2 - 1, center.windX, 0.35f);
        float flowZ = mix(flowNoiseZ * 2 - 1, center.windZ, 0.35f);
        float flow = Math.abs(flowX) + Math.abs(flowZ);
        float advection = 0.74f / (flow + 0.15f);
        float diffusion = (1 - flow * advection) * 0.25f;
        float amount = rate * mix(0.70f, 1.0f, flowNoiseX);
        float fromWest = west == null ? 0 : (diffusion + Math.max(flowX, 0) * advection) * amount;
        float fromEast = east == null ? 0 : (diffusion + Math.max(-flowX, 0) * advection) * amount;
        float fromNorth = north == null ? 0 : (diffusion + Math.max(flowZ, 0) * advection) * amount;
        float fromSouth = south == null ? 0 : (diffusion + Math.max(-flowZ, 0) * advection) * amount;
        float stay = 1 - fromWest - fromEast - fromNorth - fromSouth;
        west = west == null ? center : west;
        east = east == null ? center : east;
        north = north == null ? center : north;
        south = south == null ? center : south;
        return new Sample(
                unit(center.humidity * stay + west.humidity * fromWest + east.humidity * fromEast
                        + north.humidity * fromNorth + south.humidity * fromSouth),
                unit(center.pressure * stay + west.pressure * fromWest + east.pressure * fromEast
                        + north.pressure * fromNorth + south.pressure * fromSouth),
                center.windX * stay + west.windX * fromWest + east.windX * fromEast
                        + north.windX * fromNorth + south.windX * fromSouth,
                center.windZ * stay + west.windZ * fromWest + east.windZ * fromEast
                        + north.windZ * fromNorth + south.windZ * fromSouth);
    }

    Sample sample(int chunkX, int chunkZ, long dayTime, double weatherSeconds, Climate climate) {
        double x = chunkX + 0.5;
        double z = chunkZ + 0.5;
        // 8000 is early afternoon and 20000 is late evening.
        double day = (Math.floorMod(dayTime, 24000L) - 8000.0) * (Math.PI / 12000.0);
        float evening = (float) ((1 - Math.cos(day)) * 0.5);
        double humidityTime = weatherSeconds * 1.5;
        double hx = x / 27 + humidityTime / 1080;
        double hz = z / 27 - humidityTime / 1450;
        float humidityBase = noise(humiditySeed, hx, hz);
        float humidityFine = noise(humiditySeed ^ 0x632ae584L, hx * 2.25, hz * 2.25);
        float humidityNoise = mix(humidityBase, humidityFine, 0.25f) - 0.5f;
        float downfall = unit(climate.downfall);
        float wetness = unit(climate.wetFraction);
        float lower = mix(0.025f, 0.30f, downfall);
        float upper = mix(0.15f, 0.99f, (float) Math.sqrt(downfall) * wetness);
        lower = Math.min(lower, upper);
        float dailyHumidity = mix(0.28f, 0.75f, evening);
        float fluctuation = mix(0.52f, 1.18f, downfall) * mix(0.90f, 1.15f, evening);
        float humidity = mix(lower, upper, unit(dailyHumidity + humidityNoise * fluctuation));

        double pressureTime = weatherSeconds * 2;
        double px = pressureTime / 1900;
        double pz = pressureTime / 2600;
        float pressureBase = noise(pressureSeed, x / 40 + px, z / 40 + pz);
        float pressureFine = noise(pressureSeed ^ 0x581b7a3bL, x / 12 + px * 2.5, z / 12 + pz * 2.5);
        float pressure = unit((mix(pressureBase, pressureFine, 0.30f) - 0.5f) * 1.5f + 0.49f);

        double windTime = weatherSeconds * 3;
        double wx = x / 48 + windTime / 680;
        double wz = z / 48 - windTime / 1050;
        float curlX = (ridge(wx, wz + 0.035) - ridge(wx, wz - 0.035)) * 4.7f;
        float curlZ = (ridge(wx - 0.035, wz) - ridge(wx + 0.035, wz)) * 4.7f;
        float gustBand = noise(gustSeed, wx * 3.2, wz * 3.2);
        float gust = unit((gustBand - 0.53f) * 4)
                * noise(gustSeed ^ 0x364a27c1L, wx * 2 + windTime / 31, wz * 2 - windTime / 48);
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
