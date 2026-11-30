package art.arcane.auram.compat.adapt;

import art.arcane.adapt.AdaptConfig;
import art.arcane.adapt.engine.xp.Curves;

public final class AdaptXpProgress {
    private AdaptXpProgress() {}

    public static double displayFraction(double xp, int level, double reported) {
        AdaptConfig config = AdaptConfig.get();
        Curves curve = config.getXpCurve();
        // These curves return whole levels, so their inverse has no fractional progress.
        if (curve != Curves.SKYRIM && curve != Curves.WOW && curve.getCurve() != AuramXpCurve.INSTANCE) return reported;
        if (level >= Math.max(1, config.getExperienceMaxLevel())) return reported;

        double start = curve.getCurve().getXPForLevel(level);
        double end = curve.getCurve().getXPForLevel(level + 1);
        if (!(end > start)) return reported;
        return Math.max(0.0, Math.min(1.0, (xp - start) / (end - start)));
    }
}
