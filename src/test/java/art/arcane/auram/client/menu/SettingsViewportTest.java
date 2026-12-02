package art.arcane.auram.client.menu;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SettingsViewportTest {
    @Test
    public void keepsNativeGuiPixelsWhenThereIsRoom() {
        var pane = SettingsViewport.fit(150, 42, 660, 370, 552, 238);
        assertEquals(1.0, pane.scale(), 0.0);
        assertEquals(660, pane.nativeWidth());
        assertEquals(370, pane.nativeHeight());
        assertEquals(167, pane.screenX(17));
        assertEquals(59, pane.screenY(17));
    }

    @Test
    public void clipsAndRoutesMouseCoordinatesWithinTheScaledPane() {
        var pane = SettingsViewport.fit(132, 40, 414, 238, 552, 238);
        assertEquals(0.75, pane.scale(), 0.0);
        assertEquals(552, pane.nativeWidth());
        assertEquals(317, pane.nativeHeight());
        assertEquals(48, pane.localX(pane.screenX(48)), 0.0);
        assertEquals(64, pane.localY(pane.screenY(64)), 0.0);
        assertTrue(pane.contains(132, 40));
        assertTrue(pane.contains(545.9, 277.9));
        assertFalse(pane.contains(131.9, 100));
        assertFalse(pane.contains(546, 100));
        assertFalse(pane.contains(200, 278));
    }

    @Test
    public void shortWindowsScaleBothAxesAndKeepAllNativeControls() {
        var pane = SettingsViewport.fit(110, 40, 350, 119, 552, 238);
        assertEquals(0.5, pane.scale(), 0.0);
        assertEquals(700, pane.nativeWidth());
        assertEquals(238, pane.nativeHeight());
        assertEquals(460, pane.screenX(pane.nativeWidth()));
        assertEquals(159, pane.screenY(pane.nativeHeight()));
    }
}
