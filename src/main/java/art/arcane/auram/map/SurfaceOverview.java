package art.arcane.auram.map;

import net.minecraft.resources.ResourceLocation;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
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

/** A map pyramid with one 128-column terrain grid for every 2, 4, or 8 original tiles per axis. */
public record SurfaceOverview(long revision, SurfaceColumns columns) {
    public static final int SIZE = SurfaceTile.CHUNKS * 16;
    public static final int MAX_LEVEL = 3;
    public static final int MAX_BYTES = SurfaceTile.MAX_ENCODED_BYTES;
    private static final int MAGIC = 0x41534f02;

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
        if (pixelsPerBlock > 0.25D) return 1;
        return pixelsPerBlock > 0.125D ? 2 : 3;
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
                long revision = version == null || version.detailed() == 0 ? 0 : version.revision();
                any |= revision != 0;
                hash = (hash ^ revision) * 0x100000001b3L;
            }
        }
        return any ? (hash & Long.MAX_VALUE) | 1 : 0;
    }

    static void sample(SurfaceColumns output, Key key, int tileX, int tileZ, SurfaceTile tile) {
        int step = key.span();
        int perChunk = 16 / step;
        int offsetX = tileX * SIZE / step;
        int offsetZ = tileZ * SIZE / step;
        for (long covered = tile.version().detailed(); covered != 0; covered &= covered - 1) {
            int slot = Long.numberOfTrailingZeros(covered);
            int x0 = offsetX + slot % SurfaceTile.CHUNKS * perChunk;
            int z0 = offsetZ + slot / SurfaceTile.CHUNKS * perChunk;
            var columns = tile.columns(slot);
            for (int z = 0; z < perChunk; z++) {
                for (int x = 0; x < perChunk; x++) {
                    int source = (z * step + step / 2) * 16 + x * step + step / 2;
                    output.set((z0 + z) * SIZE + x0 + x, columns.height(source), columns.water(source),
                            columns.block(source), columns.biome(source));
                }
            }
        }
    }

    public void write(OutputStream output) throws IOException {
        var header = new DataOutputStream(output);
        header.writeInt(MAGIC);
        header.writeLong(revision);
        try (var data = new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(output)))) {
            columns.write(data);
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
        try (var data = new DataInputStream(new BufferedInputStream(new InflaterInputStream(input)))) {
            var columns = SurfaceColumns.read(data, SIZE * SIZE, false);
            if (data.read() != -1) throw new IOException("Oversized surface overview");
            return new SurfaceOverview(revision, columns);
        }
    }
}
