package art.arcane.auram.map.client;

import net.minecraft.core.BlockPos;
import org.junit.Test;

import java.util.HashSet;
import java.util.Random;

import static org.junit.Assert.*;

public class MapLightingTest {
    private static final long SECOND = 1_000_000_000L;

    @Test
    public void brightnessEasesForTenSecondsAndRetargetsWithoutJumping() {
        var shade = new MapLightAnimation();
        shade.retarget(SECOND, 0.4F);
        assertEquals(1, shade.value(SECOND), 0);
        float afterOne = shade.value(2 * SECOND);
        float afterTwo = shade.value(3 * SECOND);
        assertTrue(afterOne > afterTwo && 1 - afterOne > afterOne - afterTwo);
        assertTrue(shade.value(SECOND * 10) > 0.4F);
        assertEquals(0.4F, shade.value(SECOND * 11), 0);

        shade.retarget(12 * SECOND, 1);
        float inProgress = shade.value(14 * SECOND);
        shade.retarget(14 * SECOND, 0.6F);
        assertEquals(inProgress, shade.value(14 * SECOND), 0);
        shade.retarget(16 * SECOND, 0.6F);
        assertEquals(0.6F, shade.value(24 * SECOND), 0);
    }

    @Test
    public void nearbyLightAveragesSixteenDistinctRandomPositions() {
        var center = new BlockPos(100, 35, -200);
        var points = new HashSet<BlockPos>();
        float average = NearbyMapLight.sample(center, new Random(42), pos -> {
            assertTrue(points.add(pos.immutable()));
            assertTrue(Math.abs(pos.getX() - center.getX()) <= 6);
            assertTrue(Math.abs(pos.getY() - center.getY()) <= 1);
            assertTrue(Math.abs(pos.getZ() - center.getZ()) <= 6);
            return pos.getX() > center.getX() ? 15 : 0;
        });
        assertEquals(16, points.size());
        assertEquals(0.7F, average, 1e-6F);
        var next = new HashSet<BlockPos>();
        NearbyMapLight.sample(center, new Random(43), pos -> { next.add(pos.immutable()); return 15; });
        assertNotEquals(points, next);
    }

    @Test
    public void unavailablePositionsDoNotWashOutTheAverage() {
        var center = new BlockPos(0, 64, 0);
        assertEquals(0.56F, NearbyMapLight.sample(center, new Random(42), pos -> pos.getX() > 0 ? 4 : -1), 1e-6F);
        assertEquals(0.88F, NearbyMapLight.sample(center, new Random(42), pos -> pos.equals(center) ? 12 : -1), 1e-6F);
        assertTrue(Float.isNaN(NearbyMapLight.sample(center, new Random(42), pos -> -1)));
    }

    @Test
    public void minimapUnderOpenSkyUsesTheSameDaylightCurve() {
        var center = new BlockPos(0, 200, 0);
        for (float angle : new float[] {0F, 0.25F, 0.5F, 0.75F}) {
            float sunlight = MapDayClock.brightness(angle);
            double skyReduction = NearbyMapLight.skyLightReduction(sunlight);
            assertEquals(sunlight, NearbyMapLight.sample(center, new Random(42),
                    pos -> NearbyMapLight.effectiveLight(0, 15, skyReduction)), 1e-6F);
        }
    }

    @Test
    public void blockLightsRemainVisibleAtNightAndInDimensionsWithoutSkylight() {
        var center = new BlockPos(0, 64, 0);
        double night = NearbyMapLight.skyLightReduction(MapDayClock.brightness(0.5F));
        assertEquals(0.88F, NearbyMapLight.sample(center, new Random(42),
                pos -> NearbyMapLight.effectiveLight(12, 15, night)), 1e-6F);
        assertEquals(0.88F, NearbyMapLight.sample(center, new Random(42),
                pos -> NearbyMapLight.effectiveLight(12, 0, 0)), 1e-6F);
        assertEquals(0.40F, NearbyMapLight.sample(center, new Random(42),
                pos -> NearbyMapLight.effectiveLight(0, 0, 0)), 1e-6F);
    }

    @Test
    public void dayClockAdvancesThroughLagAndRespectsTimeCommandsAndFrozenDaylight() {
        var clock = new MapDayClock();
        assertEquals(12_000, clock.tick(1000, 12_000, true));
        assertEquals(12_001, clock.tick(1001, 12_001, true));
        assertEquals(12_002, clock.tick(1002, 12_002, true));
        // A stale server time sync rewinds both vanilla clocks together.
        long duringLag = clock.tick(982, 11_982, true);
        assertTrue(duringLag >= 12_002);
        assertTrue(clock.tick(983, 11_983, true) >= duringLag);
        assertTrue(clock.tick(984, 11_984, true) > duringLag);
        // A time command changes the sky clock independently.
        assertEquals(18_000, clock.tick(985, 18_000, true));
        assertEquals(18_000, clock.tick(986, 18_000, false));
        assertEquals(18_000, clock.tick(987, 18_000, false));
        assertEquals(18_001, clock.tick(988, 18_001, true));
        clock.reset();
        assertEquals(0, clock.tick(0, 0, true));
    }

    @Test
    public void dayClockStaysCloseThroughSustainedLowServerTickRate() {
        var clock = new MapDayClock();
        long predicted = 0;
        int clientTicks = 12_000;
        for (int tick = 0; tick <= clientTicks; tick++) {
            // A 5 TPS server sends a sync every 20 server ticks. Vanilla
            // advances its local clocks by a full tick between those packets.
            long observed = (tick / 80) * 20L + tick % 80;
            long next = clock.tick(observed, observed, true);
            assertTrue(next >= predicted);
            predicted = next;
        }
        assertTrue(predicted < clientTicks / 4L + 160);
    }

    @Test
    public void noonIsBrightAndMidnightStillHasMapContrast() {
        assertEquals(1F, MapDayClock.brightness(0), 0);
        assertEquals(0.46F, MapDayClock.brightness(0.5F), 0);
        assertEquals(0.73F, MapDayClock.brightness(0.25F), 1e-6F);
        assertEquals(MapDayClock.brightness(0.25F), MapDayClock.brightness(0.75F), 1e-6F);
    }
}
