package art.arcane.auram.compat.projecte;

import org.junit.Test;

import java.math.BigInteger;

import static org.junit.Assert.*;

public class CondenserThermalsTest {
    @Test
    public void fullBurnTripsLockoutThenAcceleratedCoolingRecoversOnTick370() {
        var thermal = new CondenserThermals();
        thermal.beginTick();
        assertTrue(thermal.tryBurn());
        thermal.burned(BigInteger.valueOf(1_500_000));
        thermal.endTick();
        assertEquals(BigInteger.valueOf(1_500_000), thermal.heat());
        assertEquals(0, thermal.cooling());
        assertFalse(thermal.tryBurn());

        for (int tick = 1; tick <= 369; tick++) {
            thermal.beginTick();
            assertFalse(thermal.tryBurn());
            thermal.endTick();
        }
        assertEquals(100, thermal.cooling());
        assertEquals(BigInteger.valueOf(103_450), thermal.heat());
        thermal.beginTick();
        assertEquals(BigInteger.valueOf(99_200), thermal.heat());
        assertFalse(thermal.overheated());
    }

    @Test
    public void coolingUsesLastTicksCounterAndClearsOnHeatAddition() {
        var thermal = new CondenserThermals();
        for (int i = 0; i < 100; i++) {
            thermal.beginTick();
            thermal.endTick();
        }
        assertEquals(100, thermal.cooling());
        thermal.beginTick();
        assertTrue(thermal.tryBurn());
        thermal.burned(BigInteger.valueOf(19_000));
        thermal.endTick();
        assertEquals(0, thermal.cooling());
        thermal.beginTick();
        assertEquals(BigInteger.valueOf(18_150), thermal.heat());
        thermal.endTick();
        thermal.beginTick();
        assertEquals(BigInteger.valueOf(17_266), thermal.heat());
    }

    @Test
    public void appliesLinearThrottleWithoutDebtAfterIdling() {
        assertEquals(100, opportunitiesAt(20_000));
        assertEquals(75, opportunitiesAt(59_500));
        assertEquals(50, opportunitiesAt(99_000));
        var thermal = new CondenserThermals();
        thermal.restore(BigInteger.valueOf(99_000), 0, 79_000, false);
        thermal.beginTick();
        thermal.endTick();
        assertEquals(0, thermal.burnProgress());
    }

    @Test
    public void maintainsLatchAtEqualityAndCapsEffectsAboveTheirRange() {
        var thermal = new CondenserThermals();
        thermal.restore(BigInteger.valueOf(20_000), 0, 0, false);
        assertEquals(0.01f, thermal.vaporRate(), 0f);
        assertEquals(2, thermal.lightLevel());
        thermal.restore(BigInteger.valueOf(100_000), 10, 0, true);
        assertFalse(thermal.tryBurn());
        thermal.restore(BigInteger.valueOf(325_000), 100, 0, true);
        assertEquals(1f, thermal.warmth(), 0f);
        assertEquals(1f, thermal.vaporRate(), 0f);
        assertEquals(8, thermal.lightLevel());
    }

    private int opportunitiesAt(int heat) {
        var thermal = new CondenserThermals();
        int accepted = 0;
        for (int attempt = 0; attempt < 100; attempt++) {
            thermal.restore(BigInteger.valueOf(heat), 0, thermal.burnProgress(), false);
            if (thermal.tryBurn()) accepted++;
        }
        return accepted;
    }
}
