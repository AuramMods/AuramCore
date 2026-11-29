package art.arcane.auram.client.menu;

import dev.ftb.mods.ftblibrary.ui.Panel;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class JournalCameraTest {
    @Test
    public void wheelDispatchKeepsTheRenderedQuestAtTheCursorWithFtbScrollOffsetsEnabled() {
        var start = new JournalCamera.View(16, -250.5, 3110.75);
        int screenX = 8;
        int screenY = 31;
        int panelX = 20;
        int panelY = 1;
        double cursorX = 511.75;
        double cursorY = 83.25;
        var root = new Panel(null) {
            @Override public int getX() { return screenX; }
            @Override public int getY() { return screenY; }
            @Override public void addWidgets() {}
            @Override public void alignWidgets() {}
        };
        class QuestCanvas extends Panel {
            private JournalCamera.View target;

            QuestCanvas() {
                super(root);
                setPos(panelX, panelY);
                setScrollX(start.scrollX());
                setScrollY(start.scrollY());
            }

            @Override public void addWidgets() {}
            @Override public void alignWidgets() {}

            @Override
            public boolean scrollPanel(double wheel) {
                // Assert that the real FTB dispatch has temporarily applied both scroll offsets.
                assertEquals(screenX + panelX + (int) -start.scrollX(), getX());
                assertEquals(screenY + panelY + (int) -start.scrollY(), getY());
                target = start.wheel(16, wheel, cursorX, cursorY, this);
                return true;
            }
        }
        var canvas = new QuestCanvas();
        root.add(canvas);

        for (double wheel : new double[] {-2.5, 1.5}) {
            assertTrue(root.mouseScrolled(wheel));
            var transition = new JournalCamera.Transition(start, canvas.target, 0);
            double questX = cursorX - screenX - panelX + start.scrollX();
            double questY = cursorY - screenY - panelY + start.scrollY();
            for (long now : new long[] {0, 100_000_000, 500_000_000, 999_999_999, 1_000_000_000}) {
                var view = transition.at(now);
                double ratio = view.zoom() / start.zoom();
                assertEquals(cursorX, screenX + panelX + questX * ratio - view.scrollX(), 1e-9);
                assertEquals(cursorY, screenY + panelY + questY * ratio - view.scrollY(), 1e-9);
            }
            assertSame(canvas.target, transition.at(1_000_000_000));
        }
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
