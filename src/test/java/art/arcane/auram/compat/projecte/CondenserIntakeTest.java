package art.arcane.auram.compat.projecte;

import org.junit.Test;

import java.math.BigDecimal;
import java.math.BigInteger;

import static org.junit.Assert.*;

public class CondenserIntakeTest {
    @Test
    public void retainsExactCarryAcrossSplitTransactions() {
        for (String ratio : new String[]{"0.05", "0.75", "1.0", "0.7541"}) {
            var intake = new CondenserIntake();
            var yield = new BigDecimal(ratio);
            var batch = intake.quote(BigInteger.valueOf(1000), Long.MAX_VALUE, yield);
            long split = 0;
            for (int item = 0; item < 1000; item++) {
                var credit = intake.quote(BigInteger.ONE, Long.MAX_VALUE, yield);
                split += credit.net();
                intake.commit(credit);
            }
            assertEquals(batch.net(), split);
            assertEquals(0, batch.remainder().compareTo(intake.carry()));
        }
    }

    @Test
    public void usesGrossForTransferAndRefusesUnrepresentableCredits() {
        var intake = new CondenserIntake();
        var yield = new BigDecimal("0.75");
        assertEquals(1000, intake.acceptedGross(1000, 1000, yield));
        assertEquals(750, intake.quote(BigInteger.valueOf(1000), 1000, yield).net());
        assertEquals(14, intake.acceptedGross(1000, 10, yield));
        assertEquals(0, intake.acceptedGross(1000, 0, yield));
        assertNull(intake.quote(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TWO), Long.MAX_VALUE, yield));
        assertEquals(Long.MAX_VALUE, intake.quote(BigInteger.valueOf(Long.MAX_VALUE), Long.MAX_VALUE, BigDecimal.ONE).net());
    }
}
