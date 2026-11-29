package art.arcane.auram.weather;

import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/** Stored sources are immutable until the next chunk event. Only their derived influence is published. */
final class WeatherFlux {
    private static final String FIELD = "auram:thaumcraft_flux";
    private static final int RADIUS = 16;
    private static final int REGION_SIZE = 64;
    private static final int MAX_CAPTURES = 4096;
    private static final List<Tap> KERNEL = kernel();

    private record Tap(int x, int z, float weight) {}

    private final ConcurrentHashMap<Long, Float> captures = new ConcurrentHashMap<>();
    private volatile Long2FloatOpenHashMap visible = new Long2FloatOpenHashMap();
    private boolean dirty = true;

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
            if (region.getFloat(FIELD, slot, 0f) != intensity) {
                region.putFloat(FIELD, slot, intensity, 0f);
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
        if (!moved && !dirty) return;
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
                float intensity = region.getFloat(FIELD, slot, 0f);
                for (var tap : KERNEL) {
                    float amount = intensity * tap.weight;
                    // Skip values that would quantize to zero in the tile.
                    if (amount < 0.5f / 255f) break;
                    long cell = WeatherSweep.key(x + tap.x, z + tap.z);
                    if (amount > spread.get(cell) && WeatherSimulation.inRange(cell, players, range)) {
                        spread.put(cell, amount);
                    }
                }
            }
        }
        visible = spread;
        dirty = false;
    }

    private static List<Tap> kernel() {
        var taps = new ArrayList<Tap>();
        for (int z = -RADIUS; z <= RADIUS; z++) {
            for (int x = -RADIUS; x <= RADIUS; x++) {
                double distance = Math.hypot(x, z);
                if (distance <= RADIUS) {
                    taps.add(new Tap(x, z, (float) Math.exp(-distance * 0.19)));
                }
            }
        }
        taps.sort(java.util.Comparator.comparingDouble(Tap::weight).reversed());
        return List.copyOf(taps);
    }
}
