package art.arcane.auram.client.performance;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ClientTickBudgetTest {
    private final ClientTickBudget budget = new ClientTickBudget();
    private final Object world = new Object();

    private int runFrame(int elapsed, long cost) {
        budget.beginFrame();
        long now = 1_000_000L;
        int count = 0;
        while (count < budget.loopLimit(elapsed, world, now)) {
            budget.startLoopTick(now);
            now += cost;
            count++;
        }
        return count;
    }

    @Test public void resumesOnAFrameWithNoNewTicks() {
        assertEquals(1, runFrame(3, 9_000_000L));
        assertEquals(2, runFrame(0, 1_000_000L));
        assertEquals(0, runFrame(0, 1_000_000L));
    }

    @Test public void yieldsOnTheBoundaryAndFinishesFastTicks() {
        assertEquals(2, runFrame(4, 4_000_000L));
        assertEquals(3, runFrame(1, 1_000_000L));
    }

    @Test public void cannotLoseTicksOrAccumulateUnboundedDebt() {
        int received = 0, completed = 0;
        for (int i=0; i<150; i++) {
            int elapsed = i % 3 == 0 ? 10 : 3;
            received += elapsed;
            completed += runFrame(elapsed, 12_000_000L);
            org.junit.Assert.assertTrue(received-completed <= 9);
        }
        assertEquals(received, completed + runFrame(0, 1));
    }

    @Test public void dropsDebtOwnedByTheDepartedWorld() {
        assertEquals(1, runFrame(10, 8_000_000L));
        budget.beginFrame();
        assertEquals(0, budget.loopLimit(0, new Object(), 1));
    }
}
