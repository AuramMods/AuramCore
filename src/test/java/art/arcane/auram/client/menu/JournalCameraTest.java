package art.arcane.auram.client.menu;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class JournalCameraTest {
    @Test
    public void zoomAnchorsAnOffCenterCursorEvenOutsideTheNativeScrollRange() {
        var start = new JournalCamera.View(16, -250, 110);
        double mouseX = 511.75;
        double mouseY = 83.25;
        var target = start.wheel(16, -2.5, mouseX, mouseY);
        var transition = new JournalCamera.Transition(start, target, 0);
        assertTrue(target.scrollX() < start.scrollX());

        for (long now : new long[] {0, 100_000_000, 500_000_000, 999_999_999, 1_000_000_000}) {
            var view = transition.at(now);
            double ratio = view.zoom() / start.zoom();
            assertEquals(mouseX, (start.scrollX() + mouseX) * ratio - view.scrollX(), 1e-9);
            assertEquals(mouseY, (start.scrollY() + mouseY) * ratio - view.scrollY(), 1e-9);
        }
        assertSame(target, transition.at(1_000_000_000));
    }

    @Test
    public void fitsAndCentersAnOffCenterGroupOfVisibleQuests() {
        var bounds = new JournalCamera.Bounds(205, 1030, 570, 1460);
        var start = new JournalCamera.View(16, 110, 905);
        var fit = bounds.fit(start.zoom(), 640, 340);
        double ratio = fit.zoom() / start.zoom();
        assertEquals(320, (205 + 570) * ratio / 2 - fit.scrollX(), 1e-9);
        assertEquals(170, (1030 + 1460) * ratio / 2 - fit.scrollY(), 1e-9);
        assertEquals(24, 1030 * ratio - fit.scrollY(), 1e-9);
        assertEquals(316, 1460 * ratio - fit.scrollY(), 1e-9);

        var savedCenter = fit.offset(320, 170);
        var restored = savedCenter.offset(-360, -190);
        assertEquals(savedCenter.scrollX(), restored.scrollX() + 360, 1e-9);
        assertEquals(savedCenter.scrollY(), restored.scrollY() + 190, 1e-9);
        assertEquals(fit.zoom(), restored.zoom(), 0);
    }

    @Test
    public void recentersSmoothlyAtTheSameZoom() {
        var start = new JournalCamera.View(28, -10, 10);
        var target = new JournalCamera.View(28, 100, 100);
        var transition = new JournalCamera.Transition(start, target, 0);
        var intermediate = transition.at(100_000_000);
        assertEquals(28, intermediate.zoom(), 0);
        assertTrue(intermediate.scrollX() > start.scrollX() && intermediate.scrollX() < target.scrollX());
        assertSame(target, transition.at(1_000_000_000));
    }
}
