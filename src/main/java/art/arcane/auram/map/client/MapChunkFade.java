package art.arcane.auram.map.client;

import java.util.BitSet;
import java.util.concurrent.TimeUnit;
import java.util.function.IntBinaryOperator;

/** The coverage and first upload time of each chunk in one terrain texture. */
public final class MapChunkFade {
    static final long DURATION = TimeUnit.SECONDS.toNanos(3);
    private static final long MISSING = Long.MIN_VALUE;

    private int minX;
    private int minZ;
    private int side;
    private long newest = MISSING;
    private long[] started = new long[0];
    private BitSet opaque = new BitSet();

    public record Coverage(BitSet visible, BitSet opaque) {
        public static Coverage scan(int side, IntBinaryOperator pixel) {
            var visible = new BitSet(side * side);
            var opaque = new BitSet(side * side);
            for (int z = 0; z < side; z++) {
                for (int x = 0; x < side; x++) {
                    int alphaBits = 0;
                    int allAlphaBits = 255;
                    for (int dz = 0; dz < 16; dz++) {
                        for (int dx = 0; dx < 16; dx++) {
                            int alpha = pixel.applyAsInt(x * 16 + dx, z * 16 + dz) >>> 24;
                            alphaBits |= alpha;
                            allAlphaBits &= alpha;
                        }
                    }
                    int index = z * side + x;
                    if (alphaBits != 0) visible.set(index);
                    if (allAlphaBits == 255) opaque.set(index);
                }
            }
            return new Coverage(visible, opaque);
        }
    }

    public void update(int x, int z, int span, Coverage coverage, long now) {
        var next = new long[span * span];
        long latest = MISSING;
        for (int row = 0; row < span; row++) {
            for (int column = 0; column < span; column++) {
                int index = row * span + column;
                long prior = startAt(x + column, z + row);
                next[index] = !coverage.visible().get(index) ? MISSING : prior == MISSING ? now : prior;
                latest = Math.max(latest, next[index]);
            }
        }
        minX = x;
        minZ = z;
        side = span;
        started = next;
        newest = latest;
        opaque = coverage.opaque();
    }

    private long startAt(int x, int z) {
        int dx = x - minX;
        int dz = z - minZ;
        return dx >= 0 && dx < side && dz >= 0 && dz < side ? started[dz * side + dx] : MISSING;
    }

    public boolean covers(int x, int z, int endX, int endZ, long now) {
        if (x < minX || z < minZ || endX > minX + side || endZ > minZ + side) return false;
        boolean animating = animating(now);
        for (int row = z; row < endZ; row++) {
            int start = (row - minZ) * side + x - minX;
            int end = start + endX - x;
            if (opaque.nextClearBit(start) < end) return false;
            if (animating) {
                for (int i = start; i < end; i++) {
                    if (now - started[i] < DURATION) return false;
                }
            }
        }
        return true;
    }

    long age(int x, int z, long now) {
        long start = started[z * side + x];
        return start == MISSING ? DURATION : now - start;
    }

    boolean animating(long now) {
        return newest != MISSING && now - newest < DURATION;
    }

    static float fraction(long elapsed) {
        return Math.max(0F, Math.min(1F, (float) elapsed / DURATION));
    }

    static float progress(long elapsed) {
        float t = fraction(elapsed);
        return (float) ((1 - Math.pow(2, -10 * t)) / (1 - 1 / 1024D));
    }
}
