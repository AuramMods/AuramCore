package art.arcane.auram.compat.projecte;

import org.junit.Test;

import java.math.BigInteger;

import static org.junit.Assert.*;

public class EmcThermalsTest {
    @Test
    public void largeBurnIsKeptAndLockoutCoolsWithTheFullRamp() {
        var thermal = new EmcThermals();
        thermal.beginTick(0);
        assertTrue(thermal.tryBurn());
        thermal.addEmc(BigInteger.valueOf(1_500_000), EmcThermals.MK2_HEAT_PER_EMC, 1.0);
        thermal.endTick();
        assertEquals(BigInteger.valueOf(1_875_000), thermal.wholeHeat());
        assertEquals(0, thermal.cooling());
        assertFalse(thermal.tryBurn());

        for (int tick = 1; tick <= 352; tick++) {
            thermal.beginTick(tick);
            assertFalse(thermal.tryBurn());
            thermal.endTick();
        }
        assertEquals(100, thermal.cooling());
        thermal.beginTick(353);
        assertEquals(BigInteger.valueOf(999_720), thermal.wholeHeat());
        assertFalse(thermal.overheated());
    }

    @Test
    public void preservesFractionalHeatAndKeepsTransferAndMachineTickInOneFrame() {
        var thermal = new EmcThermals();
        thermal.beginTick(1);
        thermal.addEmc(BigInteger.ONE, EmcThermals.MK1_HEAT_PER_EMC, 1.0);
        thermal.addEmc(BigInteger.ONE, EmcThermals.MK2_HEAT_PER_EMC, 1.0);
        assertFalse(thermal.beginTick(1));
        thermal.endTick();
        assertEquals(BigInteger.valueOf(41), thermal.heatUnits());
        assertEquals(0, thermal.cooling());
        thermal.beginTick(2);
        assertEquals(BigInteger.ZERO, thermal.wholeHeat());
        thermal.endTick();
        assertEquals(1, thermal.cooling());
    }

    @Test
    public void usesBaseCoolingAfterBurnAndAcceleratesOnQuietTicks() {
        var thermal = new EmcThermals();
        restoreAt(thermal, 20_000, 100, 0, false);
        thermal.beginTick(1);
        assertEquals(BigInteger.valueOf(17_200), thermal.wholeHeat());
        thermal.addEmc(BigInteger.valueOf(1_000), EmcThermals.MK1_HEAT_PER_EMC, 1.0);
        assertEquals(BigInteger.valueOf(18_000), thermal.wholeHeat());
        thermal.endTick();
        thermal.beginTick(2);
        assertEquals(BigInteger.valueOf(17_440), thermal.wholeHeat());
        thermal.endTick();
        thermal.beginTick(3);
        assertEquals(BigInteger.valueOf(16_857), thermal.wholeHeat());
    }

    @Test
    public void scaledHeatCarriesFractionsAcrossTransfers() {
        var thermal = new EmcThermals();
        thermal.beginTick(1);
        for (int i = 0; i < 1000; i++) thermal.addEmc(BigInteger.ONE, EmcThermals.MK1_HEAT_PER_EMC, 0.001);
        thermal.endTick();
        var stock = new EmcThermals();
        stock.beginTick(1);
        stock.addEmc(BigInteger.ONE, EmcThermals.MK1_HEAT_PER_EMC, 1.0);
        stock.endTick();
        assertEquals(stock.heatUnits(), thermal.heatUnits());
    }

    @Test
    public void throttlesBurnsAndGenerationLinearly() {
        assertEquals(100, opportunitiesAt(200_000));
        assertEquals(75, opportunitiesAt(599_500));
        assertEquals(50, opportunitiesAt(999_000));
        var thermal = new EmcThermals();
        restoreAt(thermal, 599_500, 0, 0, false);
        assertEquals(0.75, thermal.generationRate(), 0);
        restoreAt(thermal, 1_000_000, 0, thermal.burnProgress(), true);
        assertEquals(0, thermal.generationRate(), 0);
        assertFalse(thermal.tryBurn());
    }

    @Test
    public void rangesRadiationAndCapsVisibleEffects() {
        var thermal = new EmcThermals();
        restoreAt(thermal, 200_000, 0, 0, false);
        assertEquals(0.01f, thermal.vaporRate(), 0f);
        assertEquals(2, thermal.lightLevel());
        restoreAt(thermal, 1_000_000, 0, 0, true);
        assertEquals(0, thermal.radiationMultiplier(), 0);
        restoreAt(thermal, 1_000_001, 0, 0, true);
        assertEquals(0.5000005, thermal.radiationMultiplier(), 1e-12);
        restoreAt(thermal, 4_000_000, 0, 0, true);
        assertEquals(2, thermal.radiationMultiplier(), 0);
        restoreAt(thermal, 12_000_000, 0, 0, true);
        assertEquals(1f, thermal.warmth(), 0f);
        assertEquals(1f, thermal.vaporRate(), 0f);
        assertEquals(8, thermal.lightLevel());
        assertEquals(5, thermal.radiationMultiplier(), 0);
    }

    private static int opportunitiesAt(int heat) {
        var thermal = new EmcThermals();
        int accepted = 0;
        for (int attempt = 0; attempt < 100; attempt++) {
            restoreAt(thermal, heat, 0, thermal.burnProgress(), false);
            if (thermal.tryBurn()) accepted++;
        }
        return accepted;
    }

    private static void restoreAt(EmcThermals thermal, int heat, int cooling, int progress, boolean locked) {
        thermal.restore(BigInteger.valueOf(20L * heat), cooling, progress, locked);
    }
}
