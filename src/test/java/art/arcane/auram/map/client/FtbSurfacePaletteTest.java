package art.arcane.auram.map.client;

import art.arcane.auram.map.FtbSurfacePalette;

import net.minecraft.world.level.material.MapColor;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class FtbSurfacePaletteTest {
    @Test
    public void softensWaterAndVegetationInLegacyTiles() {
        var shade = MapColor.Brightness.NORMAL;
        assertEquals(0xFF9A5133, FtbSurfacePalette.color(MapColor.WATER.calculateRGBColor(shade)));
        assertEquals(0xFF358A65, FtbSurfacePalette.color(MapColor.GRASS.calculateRGBColor(shade)));
        assertEquals(0xFF40583C, FtbSurfacePalette.color(MapColor.PLANT.calculateRGBColor(shade)));
    }

    @Test
    public void keepsReliefShadingAndUnrelatedColors() {
        int previousBlue = -1;
        for (var shade : new MapColor.Brightness[]{MapColor.Brightness.LOWEST, MapColor.Brightness.LOW,
                MapColor.Brightness.NORMAL, MapColor.Brightness.HIGH}) {
            int water = FtbSurfacePalette.color(MapColor.WATER.calculateRGBColor(shade));
            int blue = water >>> 16 & 255;
            assertTrue(blue > previousBlue);
            assertEquals(255, water >>> 24);
            previousBlue = blue;

            for (var material : new MapColor[]{MapColor.COLOR_BLUE, MapColor.SNOW, MapColor.STONE}) {
                int pixel = material.calculateRGBColor(shade);
                assertEquals(pixel, FtbSurfacePalette.color(pixel));
            }
        }
        assertEquals(0, FtbSurfacePalette.color(0));
    }
}
