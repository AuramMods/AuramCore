package art.arcane.auram.internal.util;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class RegionWriteAbortTest {
    @Test
    public void compressorFailureCannotSuppressTheNextChunkCommitOnTheSameWorker() {
        var firstFailure = new IllegalStateException("failed to close the stream");
        assertFalse(RegionWriteAbort.isDiscarding());

        var thrown = assertThrows(IllegalStateException.class, () -> RegionWriteAbort.discardOnClose(() -> {
            assertTrue(RegionWriteAbort.isDiscarding());
            throw firstFailure;
        }));

        assertSame(firstFailure, thrown);
        assertFalse(RegionWriteAbort.isDiscarding());
    }

    @Test
    public void nestedCleanupKeepsTheOuterDiscardInEffect() {
        RegionWriteAbort.discardOnClose(() -> {
            RegionWriteAbort.discardOnClose(() -> assertTrue(RegionWriteAbort.isDiscarding()));
            assertTrue(RegionWriteAbort.isDiscarding());
        });
        assertFalse(RegionWriteAbort.isDiscarding());
    }
}
