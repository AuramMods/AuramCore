package art.arcane.auram.client.adapt;

import art.arcane.adapt.client.ui.kit.UiContrast;
import art.arcane.adapt.client.ui.kit.UiEase;
import art.arcane.adapt.client.ui.kit.UiTheme;

public final class AdaptDarkPalette {
    public static final int PAGE = 0xff292632;
    public static final int TOOLTIP = 0xff2d2938;
    public static final int SURFACE = 0xff373243;
    public static final int HOVER = 0xff484055;
    public static final int PRESSED = 0xff2b2736;
    public static final int BORDER = 0xff7b6e8a;
    public static final int TRACK = 0xff1d1a27;
    public static final int TEXT = 0xfff3eef9;
    public static final int MUTED = 0xffc8bed4;
    public static final int DISABLED = 0xffb9adc6;
    public static final int ACCENT = 0xffa2d8d0;
    public static final int GOOD = 0xffa6d890;
    public static final int BAD = 0xfff7a1ae;
    public static final int GOLD = 0xffeccb87;

    public static final int[] LEGACY_TEXT = {
            MUTED, 0xffa7baff, 0xffa9d49a, 0xff9bd4d5, BAD, 0xffd3abea, GOLD, MUTED,
            DISABLED, 0xffa3b9ff, GOOD, 0xff9adfe3, 0xffffb1ba, 0xffefaee7, 0xfff4de9d, TEXT
    };

    private AdaptDarkPalette() {}

    public static UiTheme theme(UiTheme base) {
        return new UiTheme(PAGE, 0xff171521, 0xff51465f, 0xff353041,
                SURFACE, HOVER, PRESSED, BORDER, 0x13b7a4cc, 0xff544a64,
                TEXT, MUTED, DISABLED, ACCENT, BAD, ACCENT, TOOLTIP, BORDER, 0xff51465f,
                0xbd0a0811, 0xff584766, TEXT, 0xff393143, TEXT, base.gap(), base.padding(),
                base.frame(), base.controlHeight(), base.tileSize(), LEGACY_TEXT);
    }

    public static int page(int rgb) {
        return UiEase.mix(PAGE, opaque(rgb), 0.12f);
    }

    public static int margin(int rgb) {
        return UiEase.mix(TRACK, opaque(rgb), 0.17f);
    }

    public static int card(int rgb, boolean skill, double highlight) {
        int base = skill ? UiEase.mix(0xff24212f, opaque(rgb), 0.17f) : PAGE;
        return UiEase.mix(base, GOLD, (float) (Math.min(1, Math.max(0, highlight)) * 0.08));
    }

    public static int accent(int rgb) {
        return readable(opaque(rgb), HOVER, UiContrast.TEXT);
    }

    public static int bar(int color, int track) {
        return readable(opaque(color), track, UiContrast.GRAPHIC);
    }

    public static int text(int argb) {
        if ((argb >>> 24) == 0) return argb;
        int adjusted = switch (argb & 0xffffff) {
            case 0x2e2216 -> TEXT;
            case 0x5a4430 -> MUTED;
            case 0x8a7860 -> DISABLED;
            case 0x2e5619 -> GOOD;
            case 0x8d261d -> BAD;
            case 0x6b440c -> GOLD;
            default -> accent(argb);
        };
        return argb & 0xff000000 | adjusted & 0xffffff;
    }

    public static int opaque(int rgb) {
        return 0xff000000 | rgb & 0xffffff;
    }

    private static int readable(int rgb, int backdrop, double ratio) {
        double minimum = (UiContrast.luminance(backdrop) + 0.05) * ratio - 0.05;
        if (UiContrast.luminance(rgb) >= minimum) return rgb;
        for (int step = 1; step <= 16; step++) {
            int candidate = UiEase.mix(rgb, 0xffffffff, step / 16.0f);
            if (UiContrast.luminance(candidate) >= minimum) return candidate;
        }
        return 0xffffffff;
    }
}
