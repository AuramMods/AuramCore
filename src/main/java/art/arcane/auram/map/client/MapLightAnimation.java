package art.arcane.auram.map.client;

import art.arcane.auram.ui.motion.MapAnimation;

final class MapLightAnimation {
    private static final long DURATION = 10_000_000_000L;

    private float start = 1;
    private float target = 1;
    private long startedAt;

    void reset(float brightness) {
        start = target = brightness;
    }

    void retarget(long now, float brightness) {
        if (target == brightness) return;
        start = value(now);
        target = brightness;
        startedAt = now;
    }

    float value(long now) {
        if (start == target) return target;
        double progress = MapAnimation.easeOut(now - startedAt, DURATION);
        return (float) (start + ((double) target - start) * progress);
    }
}
