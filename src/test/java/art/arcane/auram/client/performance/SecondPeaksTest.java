package art.arcane.auram.client.performance;

import org.junit.Test;

import static art.arcane.auram.client.performance.FrameActivity.*;
import static org.junit.Assert.*;

public class SecondPeaksTest {
    @Test
    public void ranksIndependentPeaksOncePerCompleteSecond() {
        Frame[] frames = new Frame[20];
        long[][] maxima = new long[frames.length][LANES.length];
        SecondPeaks peaks = new SecondPeaks();
        peaks.update(0, frames, maxima);
        sample(frames, maxima, 0, Lane.TICK, 150); // partial first bin
        sample(frames, maxima, 1, Lane.FRAME, 90);
        sample(frames, maxima, 10, Lane.FLOOD, 75);
        sample(frames, maxima, 5, Lane.VAPOR, 50);
        peaks.update(11, frames, maxima);
        assertFalse(peaks.ready());
        peaks.update(12, frames, maxima);
        assertEquals(Lane.FRAME, peaks.order[0]);
        assertEquals(Lane.FLOOD, peaks.order[1]);
        assertEquals(Lane.VAPOR, peaks.order[2]);
        assertEquals(75, peaks.ns[Lane.FLOOD.ordinal()]);
        sample(frames, maxima, 12, Lane.VAPOR, 80);
        peaks.update(21, frames, maxima);
        assertEquals(50, peaks.ns[Lane.VAPOR.ordinal()]);
        peaks.update(22, frames, maxima);
        assertEquals(Lane.VAPOR, peaks.order[1]);
        assertEquals(80, peaks.ns[Lane.VAPOR.ordinal()]);
        assertEquals(0, peaks.ns[Lane.FLOOD.ordinal()]);
        assertEquals(0, peaks.ns[Lane.TICK.ordinal()]); // stale ring slot for bin 20
        peaks.reset();
        assertFalse(peaks.ready());
        assertArrayEquals(LANES, peaks.order);
    }

    private static void sample(Frame[] frames, long[][] maxima, int bin, Lane lane, long value) {
        int index = bin % frames.length;
        Frame f = new Frame(0);
        f.bin = bin;
        frames[index] = f;
        maxima[index][lane.ordinal()] = value;
    }
}
