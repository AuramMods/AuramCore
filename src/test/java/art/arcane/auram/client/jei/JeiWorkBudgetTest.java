package art.arcane.auram.client.jei;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class JeiWorkBudgetTest {
    private static final long START = 123_000L;
    private static final long SMOOTH = 2_000_000L;

    @Test
    public void activeWindowKeepsTheSmoothBudget() {
        var budget = new JeiWorkBudget(START, SMOOTH, false);
        assertTrue(budget.canContinue(START + SMOOTH - 1, false, () -> false));
        assertFalse(budget.canContinue(START + SMOOTH, false, () -> false));
    }

    @Test
    public void joinBoostStopsAtTenSeconds() {
        var budget = new JeiWorkBudget(START, SMOOTH, true);
        assertTrue(budget.canContinue(START + JeiWorkBudget.JOIN_NANOS - 1, false, () -> false));
        assertFalse(budget.canContinue(START + JeiWorkBudget.JOIN_NANOS, false, () -> true));
    }

    @Test
    public void automaticModeIsRecheckedAndYieldsToProcessInput() {
        var budget = new JeiWorkBudget(START, SMOOTH, false);
        var idle = new AtomicBoolean();
        long now = START + SMOOTH;
        assertFalse(budget.canContinue(now, false, idle::get));
        idle.set(true);
        assertTrue(budget.canContinue(now, false, idle::get));
        idle.set(false);
        assertFalse(budget.canContinue(now, false, idle::get));
        assertFalse(budget.canContinue(START + JeiWorkBudget.IDLE_NANOS, false, () -> true));
    }

    @Test
    public void manualRequestOverridesAllTimeBudgets() {
        var budget = new JeiWorkBudget(START, SMOOTH, false);
        assertTrue(budget.canContinue(START + JeiWorkBudget.JOIN_NANOS, true, () -> false));
    }
}
