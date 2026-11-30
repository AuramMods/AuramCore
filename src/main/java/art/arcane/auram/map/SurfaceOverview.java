package art.arcane.auram.map;

import net.minecraft.resources.ResourceLocation;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** A map pyramid with one 128-pixel image for every 2, 4, or 8 original tiles per axis. */
public record SurfaceOverview(long revision, int[] pixels) {
    public static final int SIZE = SurfaceTile.CHUNKS * 16;
    public static final int MAX_LEVEL = 3;
    public static final int MAX_BYTES = SIZE * SIZE * Integer.BYTES + 4096;
    private static final int MAGIC = 0x41534f01;

    public record Key(ResourceLocation dimension, int level, int x, int z) {
        public int span() { return 1 << level; }
        public int minX() { return x * span(); }
        public int minZ() { return z * span(); }

        public boolean valid() {
            return level >= 1 && level <= MAX_LEVEL && Math.abs((long) x) <= 240_000 / span()
                    && Math.abs((long) z) <= 240_000 / span();
        }

        public boolean intersects(SurfaceMapView view) {
            return dimension.equals(view.dimension()) && minX() <= view.maxX() && minX() + span() > view.minX()
                    && minZ() <= view.maxZ() && minZ() + span() > view.minZ();
        }

        SurfaceTile.Key source(int dx, int dz) {
            return new SurfaceTile.Key(dimension, minX() + dx, minZ() + dz);
        }
    }

    public static int level(double pixelsPerBlock) {
        if (pixelsPerBlock >= 0.5D) return 1;
        return pixelsPerBlock >= 0.25D ? 2 : 3;
    }

    /** Enumerates a viewport in nearest-first order, including at negative coordinates. */
    public static List<Key> keys(SurfaceMapView view, int level) {
        int span = 1 << level;
        var keys = new ArrayList<Key>();
        for (int z = Math.floorDiv(view.minZ(), span); z <= Math.floorDiv(view.maxZ(), span); z++) {
            for (int x = Math.floorDiv(view.minX(), span); x <= Math.floorDiv(view.maxX(), span); x++) {
                keys.add(new Key(view.dimension(), level, x, z));
            }
        }
        keys.sort(Comparator.comparingLong(key -> {
            long x = key.minX() + span / 2 - view.centerX();
            long z = key.minZ() + span / 2 - view.centerZ();
            return x * x + z * z;
        }));
        return keys;
    }

    static long revision(Key key, Function<SurfaceTile.Key, SurfaceTile.Version> versions) {
        long hash = 0xcbf29ce484222325L;
        boolean any = false;
        for (int z = 0; z < key.span(); z++) {
            for (int x = 0; x < key.span(); x++) {
                var version = versions.apply(key.source(x, z));
                any |= version != null;
                hash = (hash ^ (version == null ? 0 : version.revision())) * 0x100000001b3L;
            }
        }
        return any ? (hash & Long.MAX_VALUE) | 1 : 0;
    }

    static void paint(int[] output, Key key, int tileX, int tileZ, SurfaceTile tile) {
        int step = key.span();
        int perChunk = 16 / step;
        int offsetX = tileX * SIZE / step;
        int offsetZ = tileZ * SIZE / step;
        for (long covered = tile.version().coverage(); covered != 0; covered &= covered - 1) {
            int slot = Long.numberOfTrailingZeros(covered);
            int x0 = offsetX + slot % SurfaceTile.CHUNKS * perChunk;
            int z0 = offsetZ + slot / SurfaceTile.CHUNKS * perChunk;
            for (int z = 0; z < perChunk; z++) {
                for (int x = 0; x < perChunk; x++) {
                    int r = 0, g = 0, b = 0, count = 0;
                    for (int dz = 0; dz < step; dz++) {
                        for (int dx = 0; dx < step; dx++) {
                            int color = FtbSurfacePalette.color(tile.pixel(slot, x * step + dx, z * step + dz));
                            if ((color >>> 24) == 0) continue;
                            r += color & 255;
                            g += color >>> 8 & 255;
                            b += color >>> 16 & 255;
                            count++;
                        }
                    }
                    if (count > 0) {
                        output[(z0 + z) * SIZE + x0 + x] = 0xff000000 | (b / count) << 16 | (g / count) << 8 | r / count;
                    }
                }
            }
        }
    }

    public void write(OutputStream output) throws IOException {
        var header = new DataOutputStream(output);
        header.writeInt(MAGIC);
        header.writeLong(revision);
        try (var data = new DataOutputStream(new DeflaterOutputStream(output))) {
            new SurfaceRasterIO().write(data, pixels, 0, pixels.length);
        }
    }

    static long readRevision(InputStream input) throws IOException {
        var header = new DataInputStream(input);
        if (header.readInt() != MAGIC) throw new IOException("Invalid surface overview header");
        long revision = header.readLong();
        if (revision <= 0) throw new IOException("Invalid surface overview revision");
        return revision;
    }

    public static SurfaceOverview read(InputStream input) throws IOException {
        long revision = readRevision(input);
        int[] pixels = new int[SIZE * SIZE];
        try (var data = new DataInputStream(new InflaterInputStream(input))) {
            new SurfaceRasterIO().read(data, pixels, 0, pixels.length);
            if (data.read() != -1) throw new IOException("Oversized surface overview raster");
        }
        return new SurfaceOverview(revision, pixels);
    }
}
