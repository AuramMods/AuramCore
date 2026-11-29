package art.arcane.auram.weather;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class WeatherFluxTest {
    @Rule
    public final TemporaryFolder world = new TemporaryFolder();

    @Test
    public void remembersEmittersAcrossRestartsAndReplacesThemOnTheNextCapture() throws Exception {
        var directory = world.getRoot().toPath();
        var centers = List.of(new WeatherSweep.Center(-64, 0));
        try (var regions = new WeatherRegionStore(directory, 16)) {
            var flux = new WeatherFlux();
            flux.capture(-64, 0, 0.5f);
            flux.capture(-64, 0, 0.9f);
            flux.drain(regions, Long.MAX_VALUE);
            flux.update(regions, centers, 24, false);
            assertEquals(0.9f, flux.snapshot().get(WeatherSweep.key(-64, 0)), 0);
            assertEquals(flux.snapshot().get(WeatherSweep.key(-60, 0)),
                    flux.snapshot().get(WeatherSweep.key(-68, 0)), 0);
            assertTrue(flux.snapshot().get(WeatherSweep.key(-48, 0)) > 0);
            assertEquals(0f, flux.snapshot().get(WeatherSweep.key(-47, 0)), 0);
            assertEquals(0.9f * (float) Math.exp(-0.19 * 8),
                    flux.snapshot().get(WeatherSweep.key(-56, 0)), 0.00001f);
        }
        try (var regions = new WeatherRegionStore(directory, 16)) {
            var flux = new WeatherFlux();
            flux.update(regions, centers, 4, false);
            assertEquals(0.9f, flux.snapshot().get(WeatherSweep.key(-64, 0)), 0);
            assertEquals(0f, flux.snapshot().get(WeatherSweep.key(-59, 0)), 0);
            flux.capture(-64, 0, 0f);
            flux.drain(regions, Long.MAX_VALUE);
            flux.update(regions, centers, 4, false);
            assertTrue(flux.snapshot().isEmpty());
        }
    }

    @Test
    public void overlapsUseTheStrongestSourceAndNeverPropagateAnAlreadySpreadValue() throws Exception {
        var directory = world.getRoot().toPath();
        try (var regions = new WeatherRegionStore(directory, 16)) {
            var flux = new WeatherFlux();
            flux.capture(0, 0, 0.5f);
            flux.capture(4, 0, 0.5f);
            flux.drain(regions, Long.MAX_VALUE);
            var centers = List.of(new WeatherSweep.Center(0, 0));
            flux.update(regions, centers, 24, true);
            float middle = flux.snapshot().get(WeatherSweep.key(2, 0));
            assertEquals(0.5f * (float) Math.exp(-0.38), middle, 0.00001f);
            flux.update(regions, centers, 24, true);
            assertEquals(middle, flux.snapshot().get(WeatherSweep.key(2, 0)), 0);
            assertEquals(0f, flux.snapshot().get(WeatherSweep.key(21, 0)), 0);
        }
    }
}
