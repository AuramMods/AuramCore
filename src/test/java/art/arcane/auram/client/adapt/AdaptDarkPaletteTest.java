package art.arcane.auram.client.adapt;

import art.arcane.adapt.client.ui.kit.UiContrast;
import art.arcane.adapt.client.ui.kit.UiTheme;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class AdaptDarkPaletteTest {
    @Test
    public void textAndLegacyColorsReadOnDarkControls() {
        UiTheme theme = AdaptDarkPalette.theme(UiTheme.LIGHT);
        for (int color : new int[] {theme.text(), theme.textMuted(), theme.textDisabled(), theme.textInverse(),
                theme.destructive()}) {
            assertTrue(UiContrast.ratio(color, theme.surfaceHover()) >= UiContrast.TEXT);
        }
        for (int color : theme.legacyColours()) {
            assertTrue("Legacy color " + Integer.toHexString(color), UiContrast.ratio(color, theme.surfaceHover()) >= UiContrast.TEXT);
        }
        assertEquals(0x40, AdaptDarkPalette.text(0x40312b37) >>> 24);
        assertEquals(0, AdaptDarkPalette.text(0));
    }

    @Test
    public void skillSurfacesStayMutedAndDistinctDuringLevelUp() {
        int red = 0xae2d42;
        int green = 0x4daa55;
        assertNotEquals(AdaptDarkPalette.page(red), AdaptDarkPalette.page(green));
        assertNotEquals(AdaptDarkPalette.card(red, true, 0), AdaptDarkPalette.card(green, true, 0));
        assertEquals(AdaptDarkPalette.card(red, false, 0), AdaptDarkPalette.card(green, false, 0));
        for (int seed : new int[] {0, 0xffffff, red, green, 0x361c77}) {
            int paper = AdaptDarkPalette.page(seed);
            int card = AdaptDarkPalette.card(seed, true, 1);
            assertTrue(UiContrast.luminance(paper) < 0.08);
            assertTrue(UiContrast.luminance(card) < 0.08);
            assertTrue(UiContrast.ratio(AdaptDarkPalette.MUTED, card) >= UiContrast.TEXT);
            assertTrue(UiContrast.ratio(AdaptDarkPalette.accent(seed), paper) >= UiContrast.TEXT);
            assertTrue(UiContrast.ratio(AdaptDarkPalette.bar(seed, AdaptDarkPalette.TRACK),
                    AdaptDarkPalette.TRACK) >= UiContrast.GRAPHIC);
        }
    }
}
