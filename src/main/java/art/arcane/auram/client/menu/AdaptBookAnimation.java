package art.arcane.auram.client.menu;

import art.arcane.auram.map.client.MapAnimation;

final class AdaptBookAnimation {
    private static final long DURATION = 250_000_000L;
    static final Frame FULL = new Frame(0, 0, 1, 1);

    record Anchor(double x, double y, double radius) {}

    record Frame(float x, float y, float scale, float opacity) {
        float screenX(int x) { return this.x + x * scale; }
        float screenY(int y) { return this.y + y * scale; }
    }

    static Frame opening(Anchor anchor, int width, int top, int height, long elapsed) {
        if (anchor == null) return between(new Frame(0, 0, 1, 0), FULL, elapsed);
        double scale = Math.max(0.015, Math.min(0.18, 2 * anchor.radius() / Math.max(width, height - top)));
        float x = (float) (anchor.x() - scale * width / 2);
        float y = (float) (anchor.y() - scale * (top + height) / 2);
        return between(new Frame(x, y, (float) scale, 0), FULL, elapsed);
    }

    static Frame closing(Frame start, int width, int top, int height, long elapsed) {
        return between(start, new Frame(-width / 8.0F, -(top + height) / 8.0F, 1.25F, 0), elapsed);
    }

    private static Frame between(Frame start, Frame end, long elapsed) {
        double progress = MapAnimation.easeOut(elapsed, DURATION);
        if (progress == 0) return start;
        if (progress == 1) return end;
        return new Frame(lerp(start.x(), end.x(), progress), lerp(start.y(), end.y(), progress),
                lerp(start.scale(), end.scale(), progress), lerp(start.opacity(), end.opacity(), progress));
    }

    private static float lerp(float from, float to, double progress) {
        return (float) (from + (to - (double) from) * progress);
    }

    private AdaptBookAnimation() {}
}
