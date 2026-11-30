package art.arcane.auram.map;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.minecraft.world.level.material.MapColor;

/** Display colors for server tiles that only have Minecraft's map palette. */
public final class FtbSurfacePalette {
    private static final Int2IntOpenHashMap COLORS = new Int2IntOpenHashMap(12);

    static {
        addShades(MapColor.WATER, 0x3C5EB3);
        addShades(MapColor.GRASS, 0x76A03E);
        addShades(MapColor.PLANT, 0x46664B);
    }

    private FtbSurfacePalette() {}

    public static int color(int pixel) {
        return COLORS.getOrDefault(pixel, pixel);
    }

    private static void addShades(MapColor source, int rgb) {
        for (MapColor.Brightness shade : MapColor.Brightness.values()) {
            int red = (rgb >> 16 & 255) * shade.modifier / 255;
            int green = (rgb >> 8 & 255) * shade.modifier / 255;
            int blue = (rgb & 255) * shade.modifier / 255;
            // NativeImage and the streamed tile both store ABGR.
            COLORS.put(source.calculateRGBColor(shade), 0xFF000000 | blue << 16 | green << 8 | red);
        }
    }
}
