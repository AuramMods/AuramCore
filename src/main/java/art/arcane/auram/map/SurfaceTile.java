package art.arcane.auram.map;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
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
    private static final int COLUMNS_MAGIC = 0x41534d03;
    private static final long MAX_REVISION = 1L << 62;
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
        public boolean contains(int slot) {
            return (detailed & (1L << slot)) != 0;
        }
    }

    public static int slot(int chunkX, int chunkZ) {
        return Math.floorMod(chunkX, CHUNKS) + Math.floorMod(chunkZ, CHUNKS) * CHUNKS;
    }

    public Version version() {
        return new Version(revision, coverage, detailed);
    }

    public boolean contains(int slot) {
        return columns[slot] != null;
    }

    public SurfaceColumns columns(int slot) {
        return columns[slot];
    }

    boolean putColumns(int slot, SurfaceColumns data) {
        if (data.sameAs(columns[slot])) return false;
        columns[slot] = data;
        coverage |= 1L << slot;
        detailed |= 1L << slot;
        revision++;
        return true;
    }

    void write(OutputStream output) throws IOException {
        DataOutputStream header = new DataOutputStream(output);
        header.writeInt(COLUMNS_MAGIC);
        header.writeLong(revision);
        header.writeLong(coverage);
        header.writeLong(detailed);
        try (var data = new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(output)))) {
            for (long remaining = detailed; remaining != 0; remaining &= remaining - 1) {
                columns[Long.numberOfTrailingZeros(remaining)].write(data);
            }
        }
    }

    public static Version readVersion(InputStream input) throws IOException {
        var header = new DataInputStream(input);
        return readVersion(header, header.readInt());
    }

    private static Version readVersion(DataInputStream header, int format) throws IOException {
        if (format != LEGACY_MAGIC && format != DETAIL_MAGIC && format != COLUMNS_MAGIC) {
            throw new IOException("Unknown surface tile format");
        }
        long revision = header.readLong();
        long coverage = header.readLong();
        long detailed = format == LEGACY_MAGIC ? 0 : header.readLong();
        if (revision <= 0 || revision >= MAX_REVISION || coverage == 0
                || (format != LEGACY_MAGIC && (detailed == 0 || (detailed & ~coverage) != 0))) {
            throw new IOException("Invalid surface tile header");
        }
        return new Version(revision, coverage, detailed);
    }

    private static boolean columnsOnly(byte[] bytes) throws IOException {
        return new DataInputStream(new ByteArrayInputStream(bytes)).readInt() == COLUMNS_MAGIC;
    }

    static byte[] forNetwork(byte[] encoded) throws IOException {
        if (columnsOnly(encoded)) return encoded;
        var tile = read(new ByteArrayInputStream(encoded));
        if (tile.detailed == 0) return new byte[0];
        var output = new ByteArrayOutputStream();
        tile.write(output);
        return output.toByteArray();
    }

    public static SurfaceTile readNetwork(byte[] encoded) throws IOException {
        if (!columnsOnly(encoded)) throw new IOException("Expected a columns-only surface tile");
        return read(new ByteArrayInputStream(encoded));
    }

    public static SurfaceTile read(InputStream input) throws IOException {
        var header = new DataInputStream(input);
        int format = header.readInt();
        Version version = readVersion(header, format);
        SurfaceTile tile = new SurfaceTile();
        tile.revision = version.revision();
        tile.coverage = version.coverage();
        tile.detailed = version.detailed();
        // Old preview-only files still identify which saved chunks can be backfilled.
        if (tile.detailed == 0) return tile;
        try (var data = new DataInputStream(new BufferedInputStream(new InflaterInputStream(input)))) {
            if (format == DETAIL_MAGIC) {
                data.skipNBytes((long) Long.bitCount(tile.coverage) * CHUNK_PIXELS * Integer.BYTES);
            }
            for (long remaining = tile.detailed; remaining != 0; remaining &= remaining - 1) {
                int slot = Long.numberOfTrailingZeros(remaining);
                tile.columns[slot] = SurfaceColumns.read(data, CHUNK_PIXELS, format == DETAIL_MAGIC);
            }
            if (data.read() != -1) throw new IOException("Unexpected surface tile data");
        }
        return tile;
    }
}
