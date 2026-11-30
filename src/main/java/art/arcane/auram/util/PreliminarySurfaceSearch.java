package art.arcane.auram.util;

import net.minecraft.server.level.ColumnPos;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseSettings;

import java.util.concurrent.atomic.LongAdder;

/** Searches the same descending sample lattice as NoiseChunk on a proven monotonic column. */
public final class PreliminarySurfaceSearch {
    static final double COLUMN_TERM_LIMIT = 1.0e12;
    public static final int UNSUPPORTED = Integer.MIN_VALUE;
    public static final boolean VERIFY = Boolean.getBoolean("auram.worldgen.verifyPrelimSearch");
    private static final boolean PROBE = VERIFY || Boolean.getBoolean("auram.worldgen.prelimSearchProbe");
    private static final double THRESHOLD = 0.390625;
    private static final LongAdder SEARCHES = new LongAdder();
    private static final LongAdder SEARCH_SAMPLES = new LongAdder();
    private static final LongAdder LINEAR_SAMPLES = new LongAdder();
    private static final LongAdder VERIFIED = new LongAdder();

    static {
        if (PROBE) Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.printf("Auram preliminary search columns=%d searchEvaluations=%d linearEvaluations=%d verified=%d%n",
                    SEARCHES.sum(), SEARCH_SAMPLES.sum(), LINEAR_SAMPLES.sum(), VERIFIED.sum());
        }, "auram-preliminary-search-probe"));
    }

    private PreliminarySurfaceSearch() {}

    static int find(DensityFunction[] terms, DensityFunction density, long column, NoiseSettings settings, int step) {
        int x = ColumnPos.getX(column);
        int z = ColumnPos.getZ(column);
        int top = settings.minY() + settings.height();
        int last = settings.height() / step;
        var topContext = new DensityFunction.SinglePointContext(x, top, z);
        double topValue = density.compute(topContext);
        if (!Double.isFinite(topValue)) return UNSUPPORTED;
        // The native scan would return immediately regardless of the rest of the column.
        if (topValue > THRESHOLD || last == 0) {
            return result(topValue > THRESHOLD ? top : Integer.MAX_VALUE, 1, 1);
        }
        for (DensityFunction term : terms) {
            if (!(Math.abs(term.compute(topContext)) <= COLUMN_TERM_LIMIT)) return UNSUPPORTED;
        }
        double bottomValue = density.compute(new DensityFunction.SinglePointContext(x, top - last * step, z));
        if (!Double.isFinite(bottomValue)) return UNSUPPORTED;
        int evaluations = terms.length + 2;
        if (bottomValue <= THRESHOLD) return result(Integer.MAX_VALUE, evaluations, last + 1);

        int lower = 0;
        int upper = last;
        while (upper - lower > 1) {
            int row = (lower + upper) >>> 1;
            double value = density.compute(new DensityFunction.SinglePointContext(x, top - row * step, z));
            if (!Double.isFinite(value)) return UNSUPPORTED;
            if (value > THRESHOLD) upper = row;
            else lower = row;
            evaluations++;
        }
        return result(top - upper * step, evaluations, upper + 1);
    }

    private static int result(int height, int evaluations, int originalEvaluations) {
        if (PROBE) {
            SEARCHES.increment();
            SEARCH_SAMPLES.add(evaluations);
            LINEAR_SAMPLES.add(originalEvaluations);
        }
        return height;
    }

    public static void verify(long column, int expected, int original) {
        if (expected != original) {
            throw new AssertionError("Preliminary search disagreed with the original scan at "
                    + new ColumnPos(ColumnPos.getX(column), ColumnPos.getZ(column))
                    + ": result " + expected + ", original " + original);
        }
        VERIFIED.increment();
    }
}
