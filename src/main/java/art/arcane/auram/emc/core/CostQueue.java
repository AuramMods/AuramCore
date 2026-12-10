package art.arcane.auram.emc.core;

import java.util.Arrays;

/**
 * Min-heap of conversion indices keyed by their current cost. A conversion pushed again with a lower key replaces its
 * older entry lazily (stale entries are skipped on poll), so cheap conversions settle first and later passes rarely
 * lower a value again.
 */
final class CostQueue {
    private double[] keys = new double[1024];
    private int[] items = new int[1024];
    private int size;
    private final double[] best;

    CostQueue(int conversions) {
        best = new double[conversions];
        Arrays.fill(best, Double.NaN);
    }

    boolean isEmpty() {
        return size == 0;
    }

    void push(int c, double key) {
        if (!Double.isNaN(best[c]) && best[c] <= key) return;
        best[c] = key;
        if (size == keys.length) {
            keys = Arrays.copyOf(keys, size * 2);
            items = Arrays.copyOf(items, size * 2);
        }
        int i = size++;
        while (i > 0) {
            int parent = (i - 1) >>> 1;
            if (keys[parent] <= key) break;
            keys[i] = keys[parent];
            items[i] = items[parent];
            i = parent;
        }
        keys[i] = key;
        items[i] = c;
    }

    /** @return the cheapest queued conversion, or -1 when only stale entries remain */
    int poll() {
        while (size > 0) {
            double key = keys[0];
            int c = items[0];
            double lastKey = keys[--size];
            int lastItem = items[size];
            int i = 0;
            while (true) {
                int child = 2 * i + 1;
                if (child >= size) break;
                if (child + 1 < size && keys[child + 1] < keys[child]) child++;
                if (keys[child] >= lastKey) break;
                keys[i] = keys[child];
                items[i] = items[child];
                i = child;
            }
            if (size > 0) {
                keys[i] = lastKey;
                items[i] = lastItem;
            }
            if (best[c] == key) {
                best[c] = Double.NaN;
                return c;
            }
        }
        return -1;
    }
}
