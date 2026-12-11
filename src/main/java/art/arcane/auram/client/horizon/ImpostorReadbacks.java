package art.arcane.auram.client.horizon;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL32C;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Color transfers owned by the render thread. Each original picture array stays with its own atlas request. */
public final class ImpostorReadbacks {
    private static final int MAX_TRANSFERS = 16;
    private static final int MAX_BYTES = 16 * 1024 * 1024;
    private static final Map<int[], Transfer> transfers = new IdentityHashMap<>();
    private static final List<Completion> completions = new ArrayList<>();
    private static int bytes;

    private record Transfer(int buffer, long fence) {}
    private record Completion(int[][] pictures, Runnable publish) {}

    private ImpostorReadbacks() {}

    public static int[] stage(RenderTarget target, int side) {
        long size = (long) side * side * Integer.BYTES;
        if (size <= 0 || size > MAX_BYTES - bytes || transfers.size() >= MAX_TRANSFERS) return null;
        int previous = GL32C.glGetInteger(GL32C.GL_PIXEL_PACK_BUFFER_BINDING);
        int buffer = GL32C.glGenBuffers();
        long fence = 0;
        boolean queued = false;
        try {
            GL32C.glBindBuffer(GL32C.GL_PIXEL_PACK_BUFFER, buffer);
            GL32C.glBufferData(GL32C.GL_PIXEL_PACK_BUFFER, size, GL32C.GL_STREAM_READ);
            if (GL32C.glGetBufferParameteri(GL32C.GL_PIXEL_PACK_BUFFER, GL32C.GL_BUFFER_SIZE) != size) return null;
            GlStateManager._bindTexture(target.getColorTextureId());
            GL32C.glPixelStorei(GL32C.GL_PACK_ALIGNMENT, 4);
            GL32C.glPixelStorei(GL32C.GL_PACK_ROW_LENGTH, 0);
            GL32C.glPixelStorei(GL32C.GL_PACK_SKIP_ROWS, 0);
            GL32C.glPixelStorei(GL32C.GL_PACK_SKIP_PIXELS, 0);
            GL32C.glGetTexImage(GL32C.GL_TEXTURE_2D, 0, GL32C.GL_RGBA, GL32C.GL_UNSIGNED_BYTE, 0L);
            fence = GL32C.glFenceSync(GL32C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
            if (fence == 0) return null;
            int[] pixels = new int[(int) size / Integer.BYTES];
            transfers.put(pixels, new Transfer(buffer, fence));
            bytes += (int) size;
            queued = true;
            return pixels;
        } finally {
            GL32C.glBindBuffer(GL32C.GL_PIXEL_PACK_BUFFER, previous);
            if (!queued) {
                if (fence != 0) GL32C.glDeleteSync(fence);
                GL32C.glDeleteBuffers(buffer);
            }
        }
    }

    public static void whenReady(int[][] pictures, Runnable publish) {
        if (pending(pictures)) completions.add(new Completion(pictures, publish));
        else publish.run();
    }

    private static boolean pending(int[][] pictures) {
        if (pictures == null || transfers.isEmpty()) return false;
        for (int[] view : pictures) {
            if (transfers.containsKey(view)) return true;
        }
        return false;
    }

    public static void drain(boolean finish) {
        if (transfers.isEmpty()) return;
        int previous = GL32C.glGetInteger(GL32C.GL_PIXEL_PACK_BUFFER_BINDING);
        try {
            var it = transfers.entrySet().iterator();
            while (it.hasNext()) {
                var entry = it.next();
                Transfer transfer = entry.getValue();
                if (!finish && GL32C.glClientWaitSync(transfer.fence(), 0, 0) == GL32C.GL_TIMEOUT_EXPIRED) continue;
                GL32C.glBindBuffer(GL32C.GL_PIXEL_PACK_BUFFER, transfer.buffer());
                int[] pixels = entry.getKey();
                GL32C.glGetBufferSubData(GL32C.GL_PIXEL_PACK_BUFFER, 0, pixels);
                GL32C.glDeleteSync(transfer.fence());
                GL32C.glDeleteBuffers(transfer.buffer());
                bytes -= pixels.length * Integer.BYTES;
                it.remove();
            }
        } finally {
            GL32C.glBindBuffer(GL32C.GL_PIXEL_PACK_BUFFER, previous);
        }
        for (int i = 0; i < completions.size();) {
            Completion next = completions.get(i);
            if (!pending(next.pictures())) completions.remove(i).publish().run();
            else i++;
        }
    }
}
