package art.arcane.auram.map;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** One persisted and streamed tile. Coordinates are in tiles, with 8x8 chunks per tile. */
public final class SurfaceTile {
    public static final int CHUNKS = 8;
    public static final int CHUNK_PIXELS = 16 * 16;
    public static final int MAX_ENCODED_BYTES = 1024 * 1024;
    private static final int LEGACY_MAGIC = 0x41534d01;
    private static final int DETAIL_MAGIC = 0x41534d02;
    private static final long DETAIL_REVISION = 1L << 62;
    private final int[] pixels = new int[CHUNKS * CHUNKS * CHUNK_PIXELS];
    private final SurfaceColumns[] columns = new SurfaceColumns[CHUNKS * CHUNKS];
    private long coverage;
    private long detailed;
    private long revision;

    public record Key(ResourceLocation dimension, int x, int z) {
        public static Key atChunk(ResourceLocation dimension, int x, int z) {
            return new Key(dimension, Math.floorDiv(x, CHUNKS), Math.floorDiv(z, CHUNKS));
        }

        public ChunkPos chunkAt(int slot) {
            return new ChunkPos(x * CHUNKS + slot % CHUNKS, z * CHUNKS + slot / CHUNKS);
        }
    }

    public record Version(long revision, long coverage, long detailed) {
        public Version(long revision, long coverage) {
            this(revision, coverage, 0);
        }

        public boolean contains(int slot) {
            return (coverage & (1L << slot)) != 0;
        }

        long streamRevision(boolean detailSupported) {
            return detailSupported ? revision : revision & ~DETAIL_REVISION;
        }
    }

    public static int slot(int chunkX, int chunkZ) {
        return Math.floorMod(chunkX, CHUNKS) + Math.floorMod(chunkZ, CHUNKS) * CHUNKS;
    }

    public Version version() {
        return new Version(detailed == 0 ? revision : revision | DETAIL_REVISION, coverage, detailed);
    }

    public boolean contains(int slot) {
        return (coverage & (1L << slot)) != 0;
    }

    public int pixel(int slot, int x, int z) {
        return pixels[slot * CHUNK_PIXELS + z * 16 + x];
    }

    public SurfaceColumns columns(int slot) {
        return columns[slot];
    }

    boolean putColumns(int slot, SurfaceColumns data) {
        if (!contains(slot) || data.sameAs(columns[slot])) return false;
        columns[slot] = data;
        detailed |= 1L << slot;
        revision++;
        return true;
    }

    /** The worker owns mutable tiles and increments the revision for each changed chunk. */
    boolean put(int slot, int[] colors) {
        int offset = slot * CHUNK_PIXELS;
        boolean changed = (coverage & (1L << slot)) == 0;
        for (int i = 0; i < CHUNK_PIXELS; i++) {
            changed |= pixels[offset + i] != colors[i];
            pixels[offset + i] = colors[i];
        }
        if (changed) {
            coverage |= 1L << slot;
            revision++;
        }
        return changed;
    }

    void write(OutputStream output) throws IOException {
        write(output, true);
    }

    void write(OutputStream output, boolean includeDetails) throws IOException {
        long detailMask = includeDetails ? detailed : 0;
        DataOutputStream header = new DataOutputStream(output);
        header.writeInt(detailMask == 0 ? LEGACY_MAGIC : DETAIL_MAGIC);
        header.writeLong(revision);
        header.writeLong(coverage);
        if (detailMask != 0) header.writeLong(detailMask);
        try (DataOutputStream data = new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(output)))) {
            for (long remaining = coverage; remaining != 0; remaining &= remaining - 1) {
                int offset = Long.numberOfTrailingZeros(remaining) * CHUNK_PIXELS;
                for (int i = 0; i < CHUNK_PIXELS; i++) {
                    data.writeInt(pixels[offset + i]);
                }
            }
            for (long remaining = detailMask; remaining != 0; remaining &= remaining - 1) {
                columns[Long.numberOfTrailingZeros(remaining)].write(data);
            }
        }
    }

    public static Version readVersion(InputStream input) throws IOException {
        DataInputStream header = new DataInputStream(input);
        int format = header.readInt();
        if (format != LEGACY_MAGIC && format != DETAIL_MAGIC) {
            throw new IOException("Unknown surface tile format");
        }
        long revision = header.readLong();
        long coverage = header.readLong();
        long detailed = format == DETAIL_MAGIC ? header.readLong() : 0;
        if (revision <= 0 || revision >= DETAIL_REVISION || coverage == 0
                || (format == DETAIL_MAGIC && (detailed == 0 || (detailed & ~coverage) != 0))) {
            throw new IOException("Invalid surface tile header");
        }
        return new Version(detailed == 0 ? revision : revision | DETAIL_REVISION, coverage, detailed);
    }

    public static SurfaceTile read(InputStream input) throws IOException {
        return read(input, true);
    }

    static SurfaceTile readPreview(InputStream input) throws IOException {
        return read(input, false);
    }

    private static SurfaceTile read(InputStream input, boolean includeColumns) throws IOException {
        Version version = readVersion(input);
        SurfaceTile tile = new SurfaceTile();
        tile.revision = version.revision() & ~DETAIL_REVISION;
        tile.coverage = version.coverage();
        tile.detailed = version.detailed();
        try (DataInputStream data = new DataInputStream(new BufferedInputStream(new InflaterInputStream(input)))) {
            for (long remaining = tile.coverage; remaining != 0; remaining &= remaining - 1) {
                int offset = Long.numberOfTrailingZeros(remaining) * CHUNK_PIXELS;
                for (int i = 0; i < CHUNK_PIXELS; i++) {
                    tile.pixels[offset + i] = data.readInt();
                }
            }
            if (!includeColumns) return tile;
            for (long remaining = tile.detailed; remaining != 0; remaining &= remaining - 1) {
                int slot = Long.numberOfTrailingZeros(remaining);
                tile.columns[slot] = SurfaceColumns.read(data);
            }
            if (data.read() != -1) {
                throw new IOException("Unexpected surface tile data");
            }
        }
        return tile;
    }
}
