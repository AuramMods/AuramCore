package art.arcane.auram.map;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/** Reuses a staging buffer for the big-endian pixels in the existing map formats. */
final class SurfaceRasterIO {
    private static final int PIXELS_PER_BATCH = 1024;
    private final byte[] bytes = new byte[PIXELS_PER_BATCH * Integer.BYTES];
    private final IntBuffer pixels = ByteBuffer.wrap(bytes).asIntBuffer();

    void read(DataInputStream input, int[] target, int offset, int count) throws IOException {
        while (count > 0) {
            int batch = Math.min(count, PIXELS_PER_BATCH);
            input.readFully(bytes, 0, batch * Integer.BYTES);
            pixels.clear();
            pixels.get(target, offset, batch);
            offset += batch;
            count -= batch;
        }
    }

    void write(DataOutputStream output, int[] source, int offset, int count) throws IOException {
        while (count > 0) {
            int batch = Math.min(count, PIXELS_PER_BATCH);
            pixels.clear();
            pixels.put(source, offset, batch);
            output.write(bytes, 0, batch * Integer.BYTES);
            offset += batch;
            count -= batch;
        }
    }
}
