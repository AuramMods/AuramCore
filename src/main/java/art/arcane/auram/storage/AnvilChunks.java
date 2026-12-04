package art.arcane.auram.storage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;

final class AnvilChunks implements PackedRegion.Chunks, AutoCloseable {
    private static final int SECTOR = 4096;
    private final FileChannel file;
    private final int[] locations = new int[PackedRegion.SLOTS];

    AnvilChunks(Path path) throws IOException {
        file = FileChannel.open(path);
        try {
            var header = PackedRegion.read(file, 0, 8192);
            long fileSize = file.size();
            var used = new BitSet();
            used.set(0, 2);
            for (int slot = 0; slot < locations.length; slot++) {
                int entry = header.getInt();
                if (entry == 0) continue;
                int sector = entry >>> 8;
                int count = entry & 255;
                int overlap = used.nextSetBit(sector);
                if (count == 0 || (overlap >= 0 && overlap < sector + count)
                        || (long) sector * SECTOR > fileSize - 5) {
                    throw new IOException("Invalid sector allocation in " + path);
                }
                used.set(sector, sector + count);
                locations[slot] = entry;
            }
        } catch (IOException | RuntimeException | Error failure) {
            try { file.close(); } catch (IOException close) { failure.addSuppressed(close); }
            throw failure;
        }
    }

    @Override
    public byte[] read(int slot) throws IOException {
        int entry = locations[slot];
        if (entry == 0) return null;
        long offset = (long) (entry >>> 8) * SECTOR;
        var record = PackedRegion.read(file, offset, 5);
        int length = record.getInt();
        int codec = record.get() & 255;
        if (length < 2 || length > (entry & 255) * SECTOR - 4) throw new IOException("Invalid Anvil record length");
        var payload = new ByteArrayInputStream(PackedRegion.read(file, offset + 5, length - 1).array());
        try (InputStream nbt = switch (codec) {
            case 1 -> new GZIPInputStream(payload);
            case 2 -> new InflaterInputStream(payload);
            case 3 -> payload;
            default -> throw new IOException("Unsupported or external Anvil chunk codec " + codec);
        }) {
            byte[] bytes = nbt.readNBytes(PackedRegion.MAX_CHUNK + 1);
            if (bytes.length == 0 || bytes.length > PackedRegion.MAX_CHUNK) throw new IOException("Invalid Anvil chunk size");
            return bytes;
        }
    }

    @Override
    public void close() throws IOException {
        file.close();
    }
}
