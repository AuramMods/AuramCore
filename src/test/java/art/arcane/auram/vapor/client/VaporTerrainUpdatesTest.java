package art.arcane.auram.vapor.client;

import art.arcane.auram.field.VoxelGrid.Position;
import art.arcane.auram.field.VoxelOccupancy.SectionOccupancy;
import org.junit.Test;

import java.util.BitSet;
import java.util.HashMap;

import static org.junit.Assert.*;

public class VaporTerrainUpdatesTest {
    @Test public void coalescesTravelAndRemovalWhileWorkerIsStarved() {
        var mailbox = new VaporTerrainUpdates();
        var edits = new HashMap<Position, SectionOccupancy>();
        var workerSections = new HashMap<Position, SectionOccupancy>();
        var section = new SectionOccupancy(new BitSet());
        var start = new Position(-16, 0, 0);
        var first = start.section();
        edits.put(first, section);
        mailbox.submit(start, edits);
        var firstBatch = mailbox.take();
        // The producer can submit again before the first batch is applied.
        edits.put(first, null);
        mailbox.submit(start, edits);
        for (int i = 1; i <= 1000; i++) {
            var origin = new Position(i * 512, 0, 0);
            var key = origin.section();
            edits.put(key, section);
            mailbox.submit(origin, edits);
            edits.put(key, null);
            mailbox.submit(origin, edits);
        }
        mailbox.submit(start, edits);
        var snapshot = firstBatch.apply(workerSections);
        assertEquals(section, snapshot.sections().get(first));
        var last = mailbox.take();
        assertEquals(1, last.edits().size());
        assertTrue(last.apply(workerSections).sections().isEmpty());
        assertEquals(1, snapshot.sections().size());
        assertNull(mailbox.take());
    }
}
