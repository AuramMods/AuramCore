package art.arcane.auram.client.adapt;

import art.arcane.adapt.client.ui.UiDraw;

public final class AdaptBookText {
    private static final float SCALE = 0.8F;

    private AdaptBookText() {}

    public static int wrapWidth(int width) {
        return Math.max(1, (int) (width * 5L / 4));
    }

    public static int scaledHeight(int height) {
        return (int) Math.ceil((double) height * 4 / 5);
    }

    public static int draw(UiDraw draw, String text, int x, int y, int width, int color, boolean shadow) {
        draw.pushPose();
        try {
            draw.translate(x, y);
            draw.scale(SCALE, SCALE);
            return scaledHeight(draw.wrappedText(text, 0, 0, wrapWidth(width), color, shadow));
        } finally {
            draw.popPose();
        }
    }
}
