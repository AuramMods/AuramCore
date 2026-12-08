package art.arcane.auram.client.performance;

import java.util.Arrays;
import java.util.Comparator;
import static art.arcane.auram.client.performance.FrameActivity.*;

/** Publish one immutable-in-time ranking per measured second, using the same bins as the graph. */
final class SecondPeaks {
    private static final int BINS = 10;
    final long[] ns = new long[LANES.length];
    final Lane[] order = LANES.clone();
    private final Comparator<Lane> byPeak = Comparator.<Lane>comparingLong(lane -> ns[lane.ordinal()])
            .reversed().thenComparingInt(Lane::ordinal);
    private long firstBin = Long.MIN_VALUE;
    private long published = -1;

    void reset() {
        firstBin = Long.MIN_VALUE;
        published = -1;
        Arrays.fill(ns, 0);
        System.arraycopy(LANES, 0, order, 0, LANES.length);
    }
    boolean ready() { return published >= 0; }

    void update(long nowBin, Frame[] history, long[][] maxima) {
        if (firstBin == Long.MIN_VALUE) firstBin = nowBin + 1;
        // Allow one further bin for asynchronous GPU readbacks without waiting on the driver.
        long completed = Math.floorDiv(nowBin - firstBin - 1, BINS) - 1;
        if (completed <= published) return;
        published = completed;
        long start = firstBin + completed * BINS;
        Arrays.fill(ns, 0);
        for (long bin = start; bin < start + BINS; bin++) {
            int index = Math.floorMod(bin, history.length);
            Frame f = history[index];
            if (f == null || f.bin != bin) continue;
            for (int i = 0; i < ns.length; i++) ns[i] = Math.max(ns[i], maxima[index][i]);
        }
        // Keep the total as a reference above the ranked, overlapping components.
        Arrays.sort(order, 1, order.length, byPeak);
    }
}
