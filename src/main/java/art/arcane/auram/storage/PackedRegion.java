package art.arcane.auram.storage;

import com.github.luben.zstd.Zstd;
import com.github.luben.zstd.ZstdCompressCtx;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.zip.CRC32C;

public final class PackedRegion implements AutoCloseable {
    public static final int SLOTS = 1024;
    public static final int MAX_CHUNK = 32 * 1024 * 1024;
    private static final long MAGIC = 0x415552414D524731L;
    private static final int GROUP_WIDTH = 8;
    private static final int SIDE = 32 / GROUP_WIDTH;
    public static final int GROUP_COUNT = SIDE * SIDE;
    public static final int GROUP_SLOTS = GROUP_WIDTH * GROUP_WIDTH;
    private static final int HEADER = 8 + GROUP_COUNT * 16;
    private static final int MAX_FRAME = 128 * 1024 * 1024;
    private static final int JOURNAL_HEADER = 12;
    private static final int RECORD_MAGIC = 0x4a524e31;

    private final FileChannel file;
    private final Frame[] groups = new Frame[GROUP_COUNT];
    private final Frame[] updates = new Frame[SLOTS];
    private long frameEnd;
    private long validEnd;
    private int cachedGroup = -1;
    private byte[][] cachedChunks;
    private byte[] cachedFrame;
    private int[] chunkStarts;

    private record Frame(long offset, int size, int rawSize) {}

    public PackedRegion(Path path, boolean writable) throws IOException {
        file = writable ? FileChannel.open(path, StandardOpenOption.READ, StandardOpenOption.WRITE)
                : FileChannel.open(path, StandardOpenOption.READ);
        try {
            var header = read(file, 0, HEADER);
            if (header.getLong() != MAGIC) throw new IOException("Unsupported Auram region: " + path);
            long size = file.size();
            frameEnd = HEADER;
            for (int index = 0; index < GROUP_COUNT; index++) {
                long offset = header.getLong();
                int packed = header.getInt();
                int raw = header.getInt();
                if (offset == 0 && packed == 0 && raw == 0) continue;
                if (offset != frameEnd || packed <= 0 || packed > MAX_FRAME || raw <= 0 || raw > MAX_FRAME
                        || offset > size - packed) throw new IOException("Invalid Auram region index: " + path);
                groups[index] = new Frame(offset, packed, raw);
                frameEnd += packed;
            }
            validEnd = frameEnd;
            while (size - validEnd >= JOURNAL_HEADER + Integer.BYTES) {
                var entry = read(file, validEnd, JOURNAL_HEADER);
                int slot = entry.getInt();
                int raw = entry.getInt();
                int packed = entry.getInt();
                if (slot < 0 || slot >= SLOTS || raw < 0 || raw > MAX_CHUNK || packed < 0 || packed > MAX_FRAME
                        || (packed == 0) != (raw == 0)) break;
                long offset = validEnd + JOURNAL_HEADER;
                if (offset > size - packed - Integer.BYTES
                        || read(file, offset + packed, Integer.BYTES).getInt() != RECORD_MAGIC) break;
                updates[slot] = new Frame(offset, packed, raw);
                validEnd = offset + packed + Integer.BYTES;
            }
        } catch (IOException | RuntimeException | Error failure) {
            try { file.close(); } catch (IOException close) { failure.addSuppressed(close); }
            throw failure;
        }
    }

    public static Path alternate(Path anvil) {
        String name = anvil.getFileName().toString();
        return anvil.resolveSibling(name.substring(0, name.length() - 4) + ".auram");
    }

    public static PackedRegion create(Path path) throws IOException {
        var staged = java.nio.file.Files.createTempFile(path.getParent(), ".auram-staged-", ".tmp");
        try {
            try (var output = FileChannel.open(staged, StandardOpenOption.WRITE)) {
                write(output, ByteBuffer.allocate(HEADER).putLong(MAGIC).position(HEADER).flip());
                output.force(true);
            }
            java.nio.file.Files.move(staged, path, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            return new PackedRegion(path, true);
        } finally {
            java.nio.file.Files.deleteIfExists(staged);
        }
    }

    public static int slot(int chunkX, int chunkZ) {
        return (chunkX & 31) | ((chunkZ & 31) << 5);
    }

    public static int slotInGroup(int group, int index) {
        return (group % SIDE) * GROUP_WIDTH + index % GROUP_WIDTH
                + 32 * ((group / SIDE) * GROUP_WIDTH + index / GROUP_WIDTH);
    }

    public byte[] chunk(int slot) throws IOException {
        var update = updates[slot];
        if (update != null) return update.size == 0 ? null : decode(update);
        return baseChunk(slot);
    }

    /** Read one chunk without materializing the other payloads in its compressed group. */
    public ByteArrayInputStream chunkStream(int slot) throws IOException {
        var update = updates[slot];
        if (update != null) return update.size == 0 ? null : new ByteArrayInputStream(decode(update));
        int index = loadBaseGroup(slot);
        if (index < 0) return null;
        if (cachedChunks != null) {
            byte[] bytes = cachedChunks[index];
            return bytes == null ? null : new ByteArrayInputStream(bytes);
        }
        int size = chunkLength(index);
        return size == 0 ? null : new ByteArrayInputStream(cachedFrame, chunkStarts[index], size);
    }

    private byte[] baseChunk(int slot) throws IOException {
        int requested = loadBaseGroup(slot);
        if (requested < 0) return null;
        if (cachedChunks == null) {
            byte[][] chunks = new byte[GROUP_SLOTS][];
            for (int index = 0; index < GROUP_SLOTS; index++) {
                int size = chunkLength(index);
                if (size > 0) chunks[index] = Arrays.copyOfRange(cachedFrame, chunkStarts[index], chunkStarts[index] + size);
            }
            cachedChunks = chunks;
            cachedFrame = null;
        }
        return cachedChunks[requested];
    }

    private int chunkLength(int index) {
        return chunkStarts[index + 1] - Integer.BYTES - chunkStarts[index];
    }

    private int loadBaseGroup(int slot) throws IOException {
        int group = (slot % 32) / GROUP_WIDTH + SIDE * (slot / 32 / GROUP_WIDTH);
        if (groups[group] == null) return -1;
        if (cachedGroup != group) {
            var decoded = ByteBuffer.wrap(decode(groups[group]));
            int[] starts = new int[GROUP_SLOTS + 1];
            for (int index = 0; index < GROUP_SLOTS; index++) {
                if (decoded.remaining() < Integer.BYTES) throw new IOException("Truncated Auram chunk group");
                int size = decoded.getInt();
                if (size < 0 || size > MAX_CHUNK || size > decoded.remaining()) {
                    throw new IOException("Invalid Auram chunk length: " + size);
                }
                starts[index] = decoded.position();
                decoded.position(decoded.position() + size);
            }
            if (decoded.hasRemaining()) throw new IOException("Extra data in Auram chunk group");
            starts[GROUP_SLOTS] = decoded.position() + Integer.BYTES;
            chunkStarts = starts;
            cachedChunks = null;
            cachedFrame = decoded.array();
            cachedGroup = group;
        }
        return slot % GROUP_WIDTH + GROUP_WIDTH * (slot / 32 % GROUP_WIDTH);
    }

    public void append(int slot, byte[] nbt, boolean sync) throws IOException {
        if (nbt != null && (nbt.length == 0 || nbt.length > MAX_CHUNK)) throw new IOException("Invalid chunk size");
        byte[] packed = nbt == null ? new byte[0] : encode(nbt, 1);
        int raw = nbt == null ? 0 : nbt.length;
        long offset = validEnd + JOURNAL_HEADER;
        file.truncate(validEnd);
        file.position(validEnd);
        write(file, ByteBuffer.allocate(JOURNAL_HEADER).putInt(slot).putInt(raw).putInt(packed.length).flip());
        write(file, ByteBuffer.wrap(packed));
        write(file, ByteBuffer.allocate(Integer.BYTES).putInt(RECORD_MAGIC).flip());
        if (sync) file.force(true);
        updates[slot] = new Frame(offset, packed.length, raw);
        validEnd = offset + packed.length + Integer.BYTES;
    }

    public long journalBytes() {
        return validEnd - frameEnd;
    }

    public void flush() throws IOException {
        file.force(true);
    }

    @FunctionalInterface
    public interface Chunks {
        byte[] read(int slot) throws IOException;
    }

    public record Verification(int chunks, long fingerprint) {}

    public static Verification build(Path output, Chunks chunks, int level, BooleanSupplier cancelled) throws IOException {
        var crc = new CRC32C();
        int count = 0;
        var header = ByteBuffer.allocate(HEADER).putLong(MAGIC);
        try (var out = FileChannel.open(output, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            out.position(HEADER);
            for (int group = 0; group < GROUP_COUNT; group++) {
                if (cancelled.getAsBoolean()) throw new java.io.InterruptedIOException("Auram region compression cancelled");
                var raw = new ByteArrayOutputStream();
                var data = new DataOutputStream(raw);
                int present = 0;
                for (int index = 0; index < GROUP_SLOTS; index++) {
                    int slot = slotInGroup(group, index);
                    byte[] chunk = chunks.read(slot);
                    int length = chunk == null ? 0 : chunk.length;
                    if (length > MAX_CHUNK || length > MAX_FRAME - raw.size() - Integer.BYTES) {
                        throw new IOException("Chunk group exceeds Auram region limit");
                    }
                    data.writeInt(length);
                    if (length != 0) {
                        data.write(chunk);
                        fingerprint(crc, slot, chunk);
                        present++;
                    }
                }
                if (present == 0) {
                    header.putLong(0).putInt(0).putInt(0);
                    continue;
                }
                byte[] zipped = encode(raw.toByteArray(), level);
                if (zipped.length > MAX_FRAME) throw new IOException("Compressed chunk group exceeds Auram region limit");
                header.putLong(out.position()).putInt(zipped.length).putInt(raw.size());
                write(out, ByteBuffer.wrap(zipped));
                count += present;
            }
            out.position(0);
            write(out, header.flip());
            out.force(true);
        }
        return new Verification(count, crc.getValue());
    }

    public Verification verify(BooleanSupplier cancelled) throws IOException {
        var crc = new CRC32C();
        int count = 0;
        for (int group = 0; group < GROUP_COUNT; group++) {
            if (cancelled.getAsBoolean()) throw new java.io.InterruptedIOException("Auram region verification cancelled");
            for (int index = 0; index < GROUP_SLOTS; index++) {
                int slot = slotInGroup(group, index);
                byte[] bytes = chunk(slot);
                if (bytes == null) continue;
                fingerprint(crc, slot, bytes);
                count++;
            }
        }
        return new Verification(count, crc.getValue());
    }

    boolean matchesBase(Chunks source, BooleanSupplier cancelled) throws IOException {
        for (int group = 0; group < GROUP_COUNT; group++) {
            if (cancelled.getAsBoolean()) throw new java.io.InterruptedIOException("Auram region verification cancelled");
            for (int index = 0; index < GROUP_SLOTS; index++) {
                int slot = slotInGroup(group, index);
                if (!Arrays.equals(baseChunk(slot), source.read(slot))) return false;
            }
        }
        return true;
    }

    private static void fingerprint(CRC32C crc, int slot, byte[] bytes) {
        crc.update(slot >>> 8);
        crc.update(slot);
        crc.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).flip());
        crc.update(bytes, 0, bytes.length);
    }

    private byte[] decode(Frame frame) throws IOException {
        try {
            byte[] data = read(file, frame.offset, frame.size).array();
            return Zstd.decompress(data, frame.rawSize);
        } catch (RuntimeException failure) {
            throw new IOException("Decoding Auram Zstd frame", failure);
        }
    }

    private static byte[] encode(byte[] raw, int level) throws IOException {
        try (var compressor = new ZstdCompressCtx()) {
            return compressor.setLevel(level).setChecksum(true).compress(raw);
        } catch (RuntimeException failure) {
            throw new IOException("Encoding Auram Zstd frame", failure);
        }
    }

    static ByteBuffer read(FileChannel channel, long offset, int size) throws IOException {
        var out = ByteBuffer.allocate(size);
        while (out.hasRemaining()) {
            if (channel.read(out, offset + out.position()) < 0) throw new EOFException("Truncated region");
        }
        return out.flip();
    }

    private static void write(FileChannel channel, ByteBuffer data) throws IOException {
        while (data.hasRemaining()) channel.write(data);
    }

    @Override
    public void close() throws IOException {
        file.close();
    }
}
