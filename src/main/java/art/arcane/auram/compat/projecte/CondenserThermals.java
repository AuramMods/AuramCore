package art.arcane.auram.compat.projecte;

import java.math.BigInteger;

public final class CondenserThermals {
    public static final int LOCKOUT = 100_000;
    private static final int WARM = 20_000;
    private static final int HALF_SPEED = 99_000;
    private static final int FULL_RATE = 2 * (HALF_SPEED - WARM);
    private static final BigInteger LOCKOUT_HEAT = BigInteger.valueOf(LOCKOUT);

    private BigInteger heat = BigInteger.ZERO;
    private int cooling;
    private boolean overheated;
    private int burnProgress;
    private boolean requestedBurn;
    private boolean addedHeat;

    public boolean beginTick() {
        requestedBurn = false;
        addedHeat = false;
        if (heat.signum() == 0) return false;
        heat = heat.subtract(BigInteger.valueOf(850 + 34 * cooling)).max(BigInteger.ZERO);
        if (heat.compareTo(LOCKOUT_HEAT) < 0) overheated = false;
        return true;
    }

    public boolean tryBurn() {
        requestedBurn = true;
        if (overheated) return false;
        int excess = Math.max(0, Math.min(heat.intValueExact() - WARM, HALF_SPEED - WARM));
        burnProgress += FULL_RATE - excess;
        if (burnProgress < FULL_RATE) return false;
        burnProgress -= FULL_RATE;
        return true;
    }

    public void burned(BigInteger amount) {
        heat = heat.add(amount);
        addedHeat = true;
        cooling = 0;
        if (heat.compareTo(LOCKOUT_HEAT) > 0) {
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

    public BigInteger heat() {
        return heat;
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

    public void restore(BigInteger heat, int cooling, int burnProgress, boolean overheated) {
        this.heat = heat.max(BigInteger.ZERO);
        this.cooling = Math.max(0, Math.min(cooling, 100));
        this.burnProgress = Math.max(0, Math.min(burnProgress, FULL_RATE - 1));
        int comparison = this.heat.compareTo(LOCKOUT_HEAT);
        this.overheated = comparison > 0 || (comparison == 0 && overheated);
    }

    public float warmth() {
        return heat.min(LOCKOUT_HEAT).intValue() / (float) LOCKOUT;
    }

    public float vaporRate() {
        if (heat.compareTo(BigInteger.valueOf(WARM)) < 0) return 0;
        return 0.01f + 0.99f * effectProgress();
    }

    public int lightLevel() {
        if (heat.compareTo(BigInteger.valueOf(WARM)) < 0) return 0;
        return 2 + Math.round(6 * effectProgress());
    }

    private float effectProgress() {
        return (heat.min(LOCKOUT_HEAT).intValue() - WARM) / (float) (LOCKOUT - WARM);
    }
}
