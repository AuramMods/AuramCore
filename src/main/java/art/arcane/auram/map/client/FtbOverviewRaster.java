package art.arcane.auram.map.client;

import art.arcane.auram.map.SurfaceOverview;
import dev.ftb.mods.ftbchunks.client.FTBChunksClientConfig;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftbchunks.client.map.color.BlockColor;
import dev.ftb.mods.ftbchunks.client.map.color.BlockColors;
import dev.ftb.mods.ftbchunks.client.map.color.ColorUtils;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biomes;

import java.awt.Color;
import java.util.HashMap;

/** Colors the reduced terrain using the same FTB block and biome palette as the detailed map. */
final class FtbOverviewRaster {
    private record PaletteEntry(BlockColor color, boolean air) {}

    private FtbOverviewRaster() {}

    static int[] render(ClientLevel level, MapManager manager, SurfaceOverview.Key key, SurfaceOverview tile) {
        var columns = tile.columns();
        int size = SurfaceOverview.SIZE;
        int step = key.span();
        int x0 = key.minX() * size;
        int z0 = key.minZ() * size;
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var plains = biomes.getHolderOrThrow(Biomes.PLAINS).value();
        int grassDarkness = FTBChunksClientConfig.GRASS_DARKNESS.get();
        int foliageDarkness = FTBChunksClientConfig.FOLIAGE_DARKNESS.get();
        int waterVisibility = FTBChunksClientConfig.WATER_VISIBILITY.get();
        double saturation = FTBChunksClientConfig.SATURATION.get();
        float shadows = FTBChunksClientConfig.SHADOWS.get().floatValue();
        boolean reduceColors = FTBChunksClientConfig.REDUCED_COLOR_PALETTE.get();
        var colors = new HashMap<ResourceLocation, PaletteEntry>();
        var position = new BlockPos.MutableBlockPos();
        var hsb = new float[3];
        var pixels = new int[size * size];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                int index = z * size + x;
                if (!columns.has(index)) continue;
                var entry = colors.computeIfAbsent(columns.block(index), id -> {
                    synchronized (manager.lock) {
                        return new PaletteEntry(manager.getBlockColor(manager.getBlockColorIndex(id)),
                                BuiltInRegistries.BLOCK.get(id).defaultBlockState().isAir());
                    }
                });
                boolean wet = columns.water(index);
                if (entry.air() && !wet) continue;
                var block = entry.color();
                var biome = biomes.get(columns.biome(index));
                if (biome == null) biome = plains;
                int y = columns.height(index);
                position.set(x0 + x * step + step / 2, y, z0 + z * step + step / 2);
                Color4I color;
                if (block == BlockColors.FOLIAGE) {
                    color = Color4I.rgb(biome.getFoliageColor()).withTint(Color4I.BLACK.withAlpha(foliageDarkness));
                } else if (block == BlockColors.GRASS) {
                    color = Color4I.rgb(biome.getGrassColor(position.getX(), position.getZ()))
                            .withTint(Color4I.BLACK.withAlpha(grassDarkness));
                } else {
                    color = block.getBlockColor(level, position).withAlpha(255);
                }
                if (wet) {
                    color = color.withTint(Color4I.rgb(biome.getWaterColor()).withAlpha(waterVisibility));
                }
                if (reduceColors) color = ColorUtils.reduce(color);
                if (saturation < 1D) {
                    Color.RGBtoHSB(color.redi(), color.greeni(), color.bluei(), hsb);
                    color = Color4I.hsb(hsb[0], (float) (hsb[1] * saturation), hsb[2]);
                }
                int north = z > 0 && columns.has(index - size) ? columns.height(index - size) : y;
                int west = x > 0 && columns.has(index - 1) ? columns.height(index - 1) : y;
                float slope = ((y > north || y > west ? 1 : 0) - (y < north || y < west ? 1 : 0)) * shadows;
                if (slope != 0F) color = ColorUtils.addBrightness(color, slope * (wet ? 0.6F : 1F));
                pixels[index] = ColorUtils.convertToNative(0xff000000 | color.rgb());
            }
        }
        return pixels;
    }
}
