package art.arcane.auram.compat.projecte;

import java.math.BigInteger;

public final class EmcThermals {
    public static final int MK1_HEAT_PER_EMC = 16;
    public static final int MK2_HEAT_PER_EMC = 25;
    private static final int UNITS_PER_HEAT = 20;
    private static final int WARM = 200_000 * UNITS_PER_HEAT;
    private static final int HALF_SPEED = 999_000 * UNITS_PER_HEAT;
    private static final int LOCKOUT = 1_000_000 * UNITS_PER_HEAT;
    private static final int FULL_RATE = 2 * (HALF_SPEED - WARM);
    private static final BigInteger HEAT_UNIT = BigInteger.valueOf(UNITS_PER_HEAT);
    private static final BigInteger LOCKOUT_HEAT = BigInteger.valueOf(LOCKOUT);
    private static final BigInteger RADIATION_CAP = LOCKOUT_HEAT.multiply(BigInteger.TEN);

    private BigInteger heatUnits = BigInteger.ZERO;
    private int cooling;
    private boolean overheated;
    private int burnProgress;
    private long tick = Long.MIN_VALUE;
    private boolean requestedBurn;
    private boolean addedHeat;
    private double heatCarry;

    public boolean beginTick(long gameTime) {
        if (tick == gameTime) return false;
        tick = gameTime;
        requestedBurn = false;
        addedHeat = false;
        if (heatUnits.signum() == 0) return false;
        // 560 heat at cooling 0, 2,800 at cooling 100.
        heatUnits = heatUnits.subtract(BigInteger.valueOf(11_200L + 448L * cooling)).max(BigInteger.ZERO);
        if (heatUnits.compareTo(LOCKOUT_HEAT) < 0) overheated = false;
        return true;
    }

    public boolean tryBurn() {
        requestedBurn = true;
        if (overheated) return false;
        burnProgress += rate();
        if (burnProgress < FULL_RATE) return false;
        burnProgress -= FULL_RATE;
        return true;
    }

    public double generationRate() {
        return overheated ? 0 : rate() / (double) FULL_RATE;
    }

    private int rate() {
        int excess = Math.max(0, Math.min(heatUnits.intValueExact() - WARM, HALF_SPEED - WARM));
        return FULL_RATE - excess;
    }

    public void addEmc(BigInteger gross, int heatPerEmc) {
        addEmc(gross, heatPerEmc, art.arcane.auram.emc.EmcEconomy.heatScale());
    }

    /**
     * Adds heat for EMC moved, in internal units. {@code scale} converts units back to stock ProjectE EMC
     * (1 / tie × heat multiplier), so heat per diamond matches the stock-value balance at multiplier 1.
     */
    public void addEmc(BigInteger gross, int heatPerEmc, double scale) {
        if (gross.signum() <= 0) return;
        java.math.BigDecimal exact = new java.math.BigDecimal(gross).multiply(java.math.BigDecimal.valueOf(heatPerEmc))
                .multiply(java.math.BigDecimal.valueOf(scale)).add(java.math.BigDecimal.valueOf(heatCarry));
        BigInteger whole = exact.toBigInteger();
        heatCarry = exact.subtract(new java.math.BigDecimal(whole)).doubleValue();
        heatUnits = heatUnits.add(whole);
        addedHeat = true;
        cooling = 0;
        if (heatUnits.compareTo(LOCKOUT_HEAT) > 0) {
            overheated = true;
            burnProgress = 0;
        }
    }

    public boolean endTick() {
        boolean changed = addedHeat;
        if (!addedHeat && cooling < 100) {
            cooling++;
            changed = true;
        }
        if (!requestedBurn && burnProgress != 0) {
            burnProgress = 0;
            changed = true;
        }
        return changed;
    }

    public BigInteger heatUnits() {
        return heatUnits;
    }

    public BigInteger wholeHeat() {
        return heatUnits.divide(HEAT_UNIT);
    }

    public int cooling() {
        return cooling;
    }

    public int burnProgress() {
        return burnProgress;
    }

    public boolean overheated() {
        return overheated;
    }

    public void restore(BigInteger units, int cooling, int burnProgress, boolean overheated) {
        heatUnits = units.max(BigInteger.ZERO);
        this.cooling = Math.max(0, Math.min(cooling, 100));
        this.burnProgress = Math.max(0, Math.min(burnProgress, FULL_RATE - 1));
        int comparison = heatUnits.compareTo(LOCKOUT_HEAT);
        this.overheated = comparison > 0 || (comparison == 0 && overheated);
        tick = Long.MIN_VALUE;
        requestedBurn = false;
        addedHeat = false;
    }

    public float warmth() {
        return heatUnits.min(LOCKOUT_HEAT).intValue() / (float) LOCKOUT;
    }

    public float vaporRate() {
        if (heatUnits.compareTo(BigInteger.valueOf(WARM)) < 0) return 0;
        return 0.01f + 0.99f * effectProgress();
    }

    public int lightLevel() {
        if (heatUnits.compareTo(BigInteger.valueOf(WARM)) < 0) return 0;
        return 2 + Math.round(6 * effectProgress());
    }

    public double radiationMultiplier() {
        if (heatUnits.compareTo(LOCKOUT_HEAT) <= 0) return 0;
        return 0.5 * heatUnits.min(RADIATION_CAP).intValue() / LOCKOUT;
    }

    private float effectProgress() {
        return (heatUnits.min(LOCKOUT_HEAT).intValue() - WARM) / (float) (LOCKOUT - WARM);
    }
}
