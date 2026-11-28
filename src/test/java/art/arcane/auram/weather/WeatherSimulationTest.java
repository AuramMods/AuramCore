package art.arcane.auram.weather;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class WeatherSimulationTest {
    @Rule
    public final TemporaryFolder world = new TemporaryFolder();

    @Test(timeout = 10000)
    public void restoresAChasedCellAndAnIndependentFieldFromDisk() throws Exception {
        var directory = world.getRoot().toPath();
        int x = -1;
        int z = 0;
        var center = new WeatherSweep.Center(x, z);
        var input = new WeatherSimulation.Input(List.of(center), 20000, 0, 5, 250, 0.15, true, List.of());
        long wet = WeatherClimate.pack(64, 0.9f, 0.7f, true);
        WeatherSimulation.Cell previous;
        try (var simulation = new WeatherSimulation(directory, 3, null)) {
            simulation.capture(x, z, new WeatherClimate(wet, wet, wet, wet));
            simulation.input(input);
            previous = awaitCell(simulation, x, z);
            assertEquals(6.5f, simulation.readField("example:flux", 900, -140, 6.5f).get(2, TimeUnit.SECONDS), 0);
            simulation.writeField("example:flux", 900, -140, 7.5f, 6.5f).get(2, TimeUnit.SECONDS);
        }
        try (var reopened = new WeatherSimulation(directory, 3, null)) {
            assertEquals(7.5f, reopened.readField("example:flux", 900, -140, 6.5f).get(2, TimeUnit.SECONDS), 0);
            reopened.input(new WeatherSimulation.Input(List.of(center), 8000, 0, 5, 250, 0.15, true, List.of()));
            var updated = awaitCell(reopened, x, z);
            assertTrue(updated.sample().humidity() < previous.sample().humidity());
            assertTrue(previous.sample().humidity() - updated.sample().humidity() < 0.08f);
            assertEquals(121, reopened.stats().requested());
            assertEquals(1, reopened.stats().eligible());
            assertEquals(1, reopened.stats().refreshed());
        }
    }

    private static WeatherSimulation.Cell awaitCell(WeatherSimulation simulation, int x, int z)
            throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (simulation.stats() == null && System.nanoTime() < deadline) {
            Thread.sleep(5);
        }
        var cell = simulation.cell(x, z);
        assertNotNull(simulation.stats());
        assertNotNull(cell);
        return cell;
    }
}
