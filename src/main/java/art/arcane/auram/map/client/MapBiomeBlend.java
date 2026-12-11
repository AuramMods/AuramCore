package art.arcane.auram.map.client;

import dev.ftb.mods.ftbchunks.client.map.BiomeBlendMode;
import dev.ftb.mods.ftblibrary.icon.Color4I;

import java.lang.ref.WeakReference;
import java.util.Arrays;

/** One region per map worker. A chunk's input includes the surrounding blend-radius border. */
public final class MapBiomeBlend {
    private static final ThreadLocal<Region> LAST_REGION = new ThreadLocal<>();

    private static final class Region {
        final WeakReference<Object> owner;
        final Tile[][] layers = new Tile[3][32 * 32];

        Region(Object owner) {
            this.owner = new WeakReference<>(owner);
        }
    }

    private final Tile[] tiles;
    private final BiomeBlendMode mode;
    private final int[][] plane;
    private int lastIndex = -1;
    private Tile last;

    public MapBiomeBlend(Object owner, int layer, BiomeBlendMode mode, int[][] plane) {
        Region region = LAST_REGION.get();
        if (region == null || region.owner.get() != owner) {
            region = new Region(owner);
            LAST_REGION.set(region);
        }
        this.tiles = region.layers[layer];
        this.mode = mode;
        this.plane = plane;
    }

    public Color4I color(int x, int z) {
        int index = (x >> 4) + 32 * (z >> 4);
        if (index != lastIndex) {
            int x0 = x & ~15, z0 = z & ~15;
            int width = 16 + 2 * mode.getBlendRadius();
            last = tiles[index];
            if (last == null || !last.matches(mode, plane, x0, z0, width)) {
                last = new Tile(mode, plane, x0, z0, width);
                tiles[index] = last;
            }
            lastIndex = index;
        }
        int pixel = last.uniform ? 0 : (x & 15) + 16 * (z & 15);
        Color4I value = last.colors[pixel];
        if (value == null) last.colors[pixel] = value = mode.doBlending(plane, x, z);
        return value;
    }

    private static final class Tile {
        final BiomeBlendMode mode;
        final int[] input;
        final boolean uniform;
        final Color4I[] colors;

        Tile(BiomeBlendMode mode, int[][] plane, int x, int z, int width) {
            this.mode = mode;
            int first = plane[x][z];
            this.uniform = constant(plane, x, z, width, first);
            this.colors = new Color4I[uniform ? 1 : 256];
            if (uniform) {
                input = new int[]{first};
            } else {
                input = new int[width * width];
                for (int i = 0; i < width; i++) {
                    System.arraycopy(plane[x + i], z, input, i * width, width);
                }
            }
        }

        boolean matches(BiomeBlendMode mode, int[][] plane, int x, int z, int width) {
            if (mode != this.mode) return false;
            if (uniform) return constant(plane, x, z, width, input[0]);
            for (int i = 0; i < width; i++) {
                if (!Arrays.equals(plane[x + i], z, z + width, input, i * width, (i + 1) * width)) return false;
            }
            return true;
        }

        private static boolean constant(int[][] plane, int x, int z, int width, int color) {
            for (int i = 0; i < width; i++) {
                int[] column = plane[x + i];
                for (int j = z; j < z + width; j++) {
                    if (column[j] != color) return false;
                }
            }
            return true;
        }
    }
}
