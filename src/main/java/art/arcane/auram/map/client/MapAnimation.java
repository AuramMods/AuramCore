package art.arcane.auram.map.client;

public final class MapAnimation {
    static final long DURATION = 1_000_000_000L;
    private static final double EXPONENT = 10 * Math.log(2);
    private static final double END = -Math.expm1(-EXPONENT);

    private MapAnimation() {}

    public static double wheelZoom(double target, double wheel) {
        return target * Math.pow(1.18, wheel);
    }

    public static double zoomBetween(double start, double target, double progress) {
        return start * Math.pow(target / start, progress);
    }

    public static double easeOut(long elapsed) {
        return easeOut(elapsed, DURATION);
    }

    public static double easeOut(long elapsed, long duration) {
        if (elapsed <= 0) return 0;
        if (elapsed >= duration) return 1;
        return -Math.expm1(-EXPONENT * elapsed / duration) / END;
    }
}
