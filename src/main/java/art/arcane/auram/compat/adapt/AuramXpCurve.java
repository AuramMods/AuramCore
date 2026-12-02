package art.arcane.auram.compat.adapt;

import art.arcane.adapt.AdaptConfig;
import art.arcane.adapt.engine.xp.NewtonCurve;

public final class AuramXpCurve implements NewtonCurve {
    public static final AuramXpCurve INSTANCE = new AuramXpCurve();

    private AuramXpCurve() {}

    @Override
    public double getXPForLevel(double level) {
        double threshold = 0.0;
        for (int current = 1; current < level; current++) {
            threshold += cost(current);
        }
        return threshold;
    }

    @Override
    public double computeLevelForXP(double xp, double tolerance) {
        if (!(xp > 0.0)) return 0.0;
        int cap = Math.max(1, AdaptConfig.get().getExperienceMaxLevel());
        double threshold = 0.0;
        for (int current = 1; current < cap; current++) {
            threshold += cost(current);
            if (xp < threshold) return current;
        }
        return cap;
    }

    private static double cost(int level) {
        return 775.0 + Math.pow(level - 1.0, 2.25);
    }
}
