package art.arcane.auram.origin;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GuidePolicyTest {
    @Test
    public void assignedSkillsNeedAvailabilityAndAtLeastOneStoredXp() {
        assertFalse(GuidePolicy.qualifies(false, 10));
        assertFalse(GuidePolicy.qualifies(true, 0));
        assertFalse(GuidePolicy.qualifies(true, 0.99));
        assertTrue(GuidePolicy.qualifies(true, 1));
    }
}
