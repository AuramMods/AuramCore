package art.arcane.auram.weather.client;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class WeatherFrameTest {
    @Test
    public void rainAndSnowKeepTheirTotalWhenTheTileReceivesAnUpdateMidBlend() {
        int saturated = (1 << 31) | (63 << 24) | (63 << 18);
        float[] rain = new float[WeatherClient.CELL_STRIDE];
        float[] snow = new float[WeatherClient.CELL_STRIDE];
        WeatherClient.decodeCell(saturated, rain, 0);
        WeatherClient.decodeCell(saturated | (1 << 30), snow, 0);
        assertEquals(1.0f, rain[WeatherClient.RAIN], 0.0f);
        assertEquals(0.0f, rain[WeatherClient.SNOW], 0.0f);
        assertEquals(0.0f, snow[WeatherClient.RAIN], 0.0f);
        assertEquals(1.0f, snow[WeatherClient.SNOW], 0.0f);

        var changing = new WeatherClient.Frame(0, 0, rain, 10, 2, snow, new int[0], null, null);
        float[] rebased = new float[WeatherClient.CELL_STRIDE];
        changing.copyAt(11, rebased);
        assertEquals(0.5f, rebased[WeatherClient.RAIN], 0.0f);
        assertEquals(0.5f, rebased[WeatherClient.SNOW], 0.0f);
        assertEquals(1.0f, changing.precipitation(0, 11), 0.0f);
        var next = new WeatherClient.Frame(0, 0, rebased, 11, 2, rain, new int[0], null, null);
        assertEquals(1.0f, next.precipitation(0, 12), 0.0f);
    }
}
