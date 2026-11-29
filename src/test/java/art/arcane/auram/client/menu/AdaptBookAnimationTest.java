package art.arcane.auram.client.menu;

import org.junit.Test;

import static org.junit.Assert.*;

public class AdaptBookAnimationTest {
    private static final int WIDTH = 640;
    private static final int TOP = 30;
    private static final int HEIGHT = 360;
    private static final long DURATION = 250_000_000L;

    @Test
    public void openingStartsAtTheNodeAndLandsExactlyOnTheViewport() {
        var anchor = new AdaptBookAnimation.Anchor(125, 190, 16);
        var start = AdaptBookAnimation.opening(anchor, WIDTH, TOP, HEIGHT, 0);
        assertEquals(125, start.screenX(WIDTH / 2), 0.0001);
        assertEquals(190, start.screenY((TOP + HEIGHT) / 2), 0.0001);
        assertEquals(32, start.scale() * WIDTH, 0.0001);
        assertEquals(0, start.opacity(), 0);

        var early = AdaptBookAnimation.opening(anchor, WIDTH, TOP, HEIGHT, DURATION / 4);
        var late = AdaptBookAnimation.opening(anchor, WIDTH, TOP, HEIGHT, DURATION / 2);
        assertTrue(early.scale() - start.scale() > late.scale() - early.scale());
        assertTrue(early.opacity() > 0 && early.opacity() < late.opacity() && late.opacity() < 1);
        assertTrue(AdaptBookAnimation.opening(anchor, WIDTH, TOP, HEIGHT, 249_000_000L).opacity() < 1);
        assertEquals(AdaptBookAnimation.FULL, AdaptBookAnimation.opening(anchor, WIDTH, TOP, HEIGHT, DURATION));
    }

    @Test
    public void openingWithoutANodeFadesAtFullSize() {
        var frame = AdaptBookAnimation.opening(null, WIDTH, TOP, HEIGHT, DURATION / 4);
        assertEquals(1, frame.scale(), 0);
        assertEquals(0, frame.x(), 0);
        assertEquals(0, frame.y(), 0);
        assertTrue(frame.opacity() > 0 && frame.opacity() < 1);
    }

    @Test
    public void closingExpandsFromItsCurrentFrameAndFadesAroundTheViewportCenter() {
        var start = AdaptBookAnimation.opening(new AdaptBookAnimation.Anchor(125, 190, 16),
                WIDTH, TOP, HEIGHT, DURATION / 6);
        assertEquals(start, AdaptBookAnimation.closing(start, WIDTH, TOP, HEIGHT, 0));
        assertTrue(AdaptBookAnimation.closing(start, WIDTH, TOP, HEIGHT, 249_000_000L).opacity() > 0);
        var end = AdaptBookAnimation.closing(start, WIDTH, TOP, HEIGHT, DURATION);
        assertEquals(1.25, end.scale(), 0);
        assertEquals(0, end.opacity(), 0);
        assertEquals(WIDTH / 2, end.screenX(WIDTH / 2), 0);
        assertEquals((TOP + HEIGHT) / 2, end.screenY((TOP + HEIGHT) / 2), 0);
    }
}
