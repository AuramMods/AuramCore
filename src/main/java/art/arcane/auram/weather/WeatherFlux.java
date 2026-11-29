package art.arcane.auram.weather;

import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/** Keeps chunk readings separate from the flux that lingers and spreads into the weather field. */
final class WeatherFlux {
    private static final String FIELD = "auram:thaumcraft_flux";
    private static final int RADIUS = 16;
    private static final int TAPER_START = 6;
    private static final int REGION_SIZE = 64;
    private static final int MAX_CAPTURES = 4096;
    private static final float RETENTION = 0.99f;
    private static final float MIN_VISIBLE = 0.5f / 255f;
    private static final List<Tap> KERNEL = kernel();

    private record Tap(int x, int z, float weight) {}

    private final ConcurrentHashMap<Long, Float> captures = new ConcurrentHashMap<>();
    private volatile Long2FloatOpenHashMap visible = new Long2FloatOpenHashMap();
    private boolean dirty = true;
    private boolean decaying;

    void capture(int x, int z, float intensity) {
        captures.put(WeatherSweep.key(x, z), intensity);
    }

    void drain(WeatherRegionStore regions, long deadline) throws IOException {
        var pending = captures.entrySet().iterator();
        for (int i = 0; i < MAX_CAPTURES && pending.hasNext() && System.nanoTime() < deadline; i++) {
            var entry = pending.next();
            long key = entry.getKey();
            float intensity = entry.getValue();
            int x = WeatherSweep.x(key);
            int z = WeatherSweep.z(key);
            var region = regions.region(x, z);
            int slot = WeatherRegionStore.slot(x, z);
            long stored = region.get(FIELD, slot, 0L);
            if (measured(stored) != intensity) {
                region.put(FIELD, slot, pack(intensity, interpreted(stored)), 0L);
                dirty = true;
            }
            captures.remove(key, intensity);
        }
    }

    boolean pending() {
        return !captures.isEmpty();
    }

    void clearVisible() {
        if (!visible.isEmpty()) {
            visible = new Long2FloatOpenHashMap();
            dirty = true;
        }
    }

    Long2FloatOpenHashMap snapshot() {
        return visible;
    }

    void update(WeatherRegionStore regions, List<WeatherSweep.Center> players, int range, boolean moved)
            throws IOException {
        if (!moved && !dirty && !decaying) return;
        dirty = true;
        var search = new LongOpenHashSet();
        int haloRange = range + RADIUS;
        for (var player : players) {
            int startX = Math.floorDiv(player.x() - haloRange, REGION_SIZE) * REGION_SIZE;
            int startZ = Math.floorDiv(player.z() - haloRange, REGION_SIZE) * REGION_SIZE;
            for (int z = startZ; z <= player.z() + haloRange; z += REGION_SIZE) {
                for (int x = startX; x <= player.x() + haloRange; x += REGION_SIZE) {
                    search.add(WeatherSweep.key(x, z));
                }
            }
        }

        var spread = new Long2FloatOpenHashMap();
        boolean stillDecaying = false;
        for (var it = search.iterator(); it.hasNext();) {
            long key = it.nextLong();
            int regionX = WeatherSweep.x(key);
            int regionZ = WeatherSweep.z(key);
            var region = regions.region(regionX, regionZ);
            var occupied = region.occupied(FIELD);
            for (int slot = occupied.nextSetBit(0); slot >= 0; slot = occupied.nextSetBit(slot + 1)) {
                int x = regionX + slot % REGION_SIZE;
                int z = regionZ + slot / REGION_SIZE;
                if (!WeatherSimulation.inRange(WeatherSweep.key(x, z), players, haloRange)) continue;
                long stored = region.get(FIELD, slot, 0L);
                float reported = measured(stored);
                float intensity = Math.max(reported, interpreted(stored) * RETENTION);
                if (intensity < MIN_VISIBLE) intensity = reported;
                if (intensity != interpreted(stored)) {
                    region.put(FIELD, slot, pack(reported, intensity), 0L);
                }
                stillDecaying |= intensity > reported;
                for (var tap : KERNEL) {
                    float amount = intensity * tap.weight;
                    // Skip values that would quantize to zero in the tile.
                    if (amount < MIN_VISIBLE) break;
                    long cell = WeatherSweep.key(x + tap.x, z + tap.z);
                    if (amount > spread.get(cell) && WeatherSimulation.inRange(cell, players, range)) {
                        spread.put(cell, amount);
                    }
                }
            }
        }
        visible = spread;
        decaying = stillDecaying;
        dirty = false;
    }

    // Older saves contain only the measured float in the low word.
    private static long pack(float measured, float interpreted) {
        return (long) Float.floatToIntBits(interpreted) << 32
                | Integer.toUnsignedLong(Float.floatToIntBits(measured));
    }

    private static float measured(long stored) {
        return Float.intBitsToFloat((int) stored);
    }

    private static float interpreted(long stored) {
        return Float.intBitsToFloat((int) (stored >>> 32));
    }

    private static List<Tap> kernel() {
        var taps = new ArrayList<Tap>();
        for (int z = -RADIUS; z <= RADIUS; z++) {
            for (int x = -RADIUS; x <= RADIUS; x++) {
                double distance = Math.hypot(x, z);
                if (distance < RADIUS) {
                    double edge = Math.min(1.0, (RADIUS - distance) / (RADIUS - TAPER_START));
                    double feather = edge * edge * (3.0 - 2.0 * edge);
                    taps.add(new Tap(x, z, (float) (Math.exp(-distance * 0.19) * feather)));
                }
            }
        }
        taps.sort(java.util.Comparator.comparingDouble(Tap::weight).reversed());
        return List.copyOf(taps);
    }
}
