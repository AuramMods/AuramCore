package art.arcane.auram.weather;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class WeatherModelTest {
    @Test
    public void enforcesPrecipitationCutoff() {
        assertEquals(0, WeatherModel.precipitation(0.15f, 0), 0);
        assertEquals(0, WeatherModel.precipitation(0.50f, 0), 0);
        assertEquals(0, WeatherModel.precipitation(0.50f, 0.10f), 0);
        assertEquals(0.1466667f, WeatherModel.precipitation(0.60f, 0), 0.000001f);
        assertEquals(1, WeatherModel.precipitation(1, 0), 0);
    }

    @Test
    public void shorterPassesRetainChaseRate() {
        double fraction = WeatherModel.alpha(0.15, 250);
        assertEquals(0.15, 1 - Math.pow(1 - fraction, 4), 0.000001);
        assertEquals(1, WeatherModel.alpha(1, 250), 0);
    }

    @Test
    public void climateModulatesHumidityWhilePressureAndWindIgnoreIt() {
        var model = new WeatherModel(42);
        var dry = new WeatherModel.Climate(0, 1, 0);
        var forest = new WeatherModel.Climate(0.8f, 0.7f, 1);
        var afternoon = model.sample(-100, 35, 8000, 120, forest);
        var evening = model.sample(-100, 35, 20000, 120, forest);
        var desert = model.sample(-100, 35, 20000, 120, dry);
        assertTrue(afternoon.humidity() < evening.humidity());
        assertTrue(desert.humidity() <= 0.15f);
        assertEquals(afternoon.pressure(), evening.pressure(), 0);
        assertEquals(evening.pressure(), desert.pressure(), 0);
        assertEquals(evening.windX(), desert.windX(), 0);
        assertEquals(evening.windZ(), desert.windZ(), 0);
        assertEquals(evening, model.sample(-100, 35, 20000, 120, forest));
    }

    @Test
    public void visitsOverlappingPlayersNearestFirstWithoutDuplicates() {
        var first = new WeatherSweep.Center(0, 0);
        var second = new WeatherSweep.Center(1, 0);
        var coverage = WeatherSweep.coverage(List.of(first, second, first), 1);
        assertEquals(12, coverage.order().size());
        assertEquals(WeatherSweep.key(0, 0), coverage.order().getLong(0));
        assertEquals(WeatherSweep.key(1, 0), coverage.order().getLong(1));
        assertEquals(12, coverage.regions().values().stream().mapToInt(java.util.BitSet::cardinality).sum());
    }
}
