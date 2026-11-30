package art.arcane.auram.compat.thaumcraft;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ThaumicSightClientTest {
    @Test
    public void fluxRadarRequiresRankTwoAndRevokesAccessOnRankLoss() {
        try {
            ThaumicSightClient.receiveRank(1);
            assertFalse(ThaumicSightClient.canSeeFluxRadar());
            ThaumicSightClient.receiveRank(2);
            assertTrue(ThaumicSightClient.canSeeFluxRadar());
            ThaumicSightClient.receiveRank(1);
            assertFalse(ThaumicSightClient.canSeeFluxRadar());
        } finally {
            ThaumicSightClient.receiveRank(0);
        }
    }
}
