package art.arcane.auram.util;

import java.util.concurrent.atomic.LongAdder;

/** Counts the real terrain hot path only when requested by the worldgen fixture. */
public final class DrySkyProbe {
    public static final boolean ENABLED = Boolean.getBoolean("auram.worldgen.drySkyProbe");
    public static final boolean VERIFY = Boolean.getBoolean("auram.worldgen.verifyDrySky");
    public static final boolean VERIFY_CELLS = Boolean.getBoolean("auram.worldgen.verifyDryCells");
    public static final LongAdder SKIPPED_CELLS = new LongAdder();
    public static final LongAdder SKIPPED_CELL_SAMPLES = new LongAdder();
    public static final LongAdder ELIGIBLE = new LongAdder();
    public static final LongAdder SKIPPED = new LongAdder();
    public static final LongAdder FALLBACK = new LongAdder();
    public static final LongAdder VERIFIED = new LongAdder();
    public static final LongAdder FLAG_REPLAYS = new LongAdder();

    static {
        if (ENABLED || VERIFY || VERIFY_CELLS) {
            Runtime.getRuntime().addShutdownHook(new Thread(DrySkyProbe::report, "auram-dry-sky-probe"));
        }
    }

    private DrySkyProbe() {}

    private static void report() {
        System.out.printf("Auram dry sky eligible=%d skipped=%d fallback=%d verified=%d flagReplays=%d skippedCells=%d skippedCellSamples=%d%n",
                ELIGIBLE.sum(), SKIPPED.sum(), FALLBACK.sum(), VERIFIED.sum(), FLAG_REPLAYS.sum(),
                SKIPPED_CELLS.sum(), SKIPPED_CELL_SAMPLES.sum());
    }
}
