package art.arcane.auram.weather;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import java.util.BitSet;
import java.util.List;

final class WeatherSweep {
    record Center(int x, int z) {}
    record Coverage(LongArrayList order, Long2ObjectLinkedOpenHashMap<BitSet> regions) {}

    private WeatherSweep() {}

    static Coverage coverage(List<Center> players, int radius) {
        var order = new LongArrayList();
        var seen = new LongOpenHashSet();
        var centers = players.stream().distinct().toList();
        for (Center center : centers) {
            add(center, 0, 0, seen, order);
        }
        for (int distance = 1; distance <= radius; distance++) {
            for (int step = -distance; step < distance; step++) {
                for (Center center : centers) {
                    add(center, step, -distance, seen, order);
                    add(center, distance, step, seen, order);
                    add(center, -step, distance, seen, order);
                    add(center, -distance, -step, seen, order);
                }
            }
        }
        var regions = new Long2ObjectLinkedOpenHashMap<BitSet>();
        for (var cells = order.iterator(); cells.hasNext();) {
            long cell = cells.nextLong();
            int x = x(cell);
            int z = z(cell);
            regions.computeIfAbsent(key(x & ~63, z & ~63), ignored -> new BitSet())
                    .set(WeatherRegionStore.slot(x, z));
        }
        return new Coverage(order, regions);
    }

    private static void add(Center center, int dx, int dz, LongOpenHashSet seen, LongArrayList ordered) {
        long cell = key(center.x + dx, center.z + dz);
        if (seen.add(cell)) {
            ordered.add(cell);
        }
    }

    static long key(int x, int z) {
        return (long) x << 32 | Integer.toUnsignedLong(z);
    }

    static int x(long key) {
        return (int) (key >> 32);
    }

    static int z(long key) {
        return (int) key;
    }
}
