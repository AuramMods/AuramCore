package art.arcane.auram.client.launch;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryStack;

final class LoadingFrame {
    private static final float[] TRACK = {0x50 / 255F, 0x50 / 255F, 0x50 / 255F, 1};
    private static final float[] FILL = {1, 1, 1, 1};

    private LoadingFrame() {}

    static boolean present(Window window, RenderTarget source, float progress) {
        long handle = window.getWindow();
        int width = window.getWidth();
        int height = window.getHeight();
        if (width <= 0 || height <= 0 || source.viewWidth <= 0 || source.viewHeight <= 0
                || source.frameBufferId <= 0 || GLFW.glfwGetCurrentContext() != handle
                || GLFW.glfwGetWindowAttrib(handle, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE
                || GL30C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING) != 0) return false;

        int thickness = Math.max(1, Math.round((float) height / window.getGuiScaledHeight()));
        draw(source, width, height, thickness, progress);
        // Polling events here could reenter the world-opening callback.
        GLFW.glfwSwapBuffers(handle);
        return true;
    }

    private static void draw(RenderTarget source, int width, int height, int thickness, float progress) {
        int originalRead = GL30C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
        boolean scissorEnabled = GL30C.glIsEnabled(GL30C.GL_SCISSOR_TEST);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var originalScissor = stack.mallocInt(4);
            var originalMask = stack.malloc(4);
            GL30C.glGetIntegerv(GL30C.GL_SCISSOR_BOX, originalScissor);
            GL30C.glGetBooleanv(GL30C.GL_COLOR_WRITEMASK, originalMask);

            try {
                // Reuse the last loading screen. No screen events, client ticks or queued work run here.
                GL30C.glDisable(GL30C.GL_SCISSOR_TEST);
                GL30C.glColorMask(true, true, true, true);
                GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, source.frameBufferId);
                GL30C.glBlitFramebuffer(0, 0, source.viewWidth, source.viewHeight, 0, 0, width, height,
                        GL30C.GL_COLOR_BUFFER_BIT, GL30C.GL_NEAREST);

                GL30C.glEnable(GL30C.GL_SCISSOR_TEST);
                GL30C.glScissor(0, 0, width, thickness);
                GL30C.glClearBufferfv(GL30C.GL_COLOR, 0, TRACK);
                int right = Math.round(width * progress);
                if (right > 0) {
                    GL30C.glScissor(0, 0, right, thickness);
                    GL30C.glClearBufferfv(GL30C.GL_COLOR, 0, FILL);
                }
            } finally {
                GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, originalRead);
                GL30C.glScissor(originalScissor.get(0), originalScissor.get(1),
                        originalScissor.get(2), originalScissor.get(3));
                if (!scissorEnabled) GL30C.glDisable(GL30C.GL_SCISSOR_TEST);
                GL30C.glColorMask(originalMask.get(0) != 0, originalMask.get(1) != 0,
                        originalMask.get(2) != 0, originalMask.get(3) != 0);
            }
        }
    }
}
