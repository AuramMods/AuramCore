package art.arcane.auram.compat.darkmode;

import com.buuz135.darkmodeeverywhere.DarkConfig;
import com.mojang.blaze3d.systems.RenderSystem;

import java.util.function.Supplier;

/**
 * Dark Mode Everywhere 1.2.5 walks the stack on every {@code GameRenderer.getPositionTexShader} call to name the
 * method that bound the shader. {@code ForgeGui.setupOverlayRenderState} binds {@code GameRenderer::getPositionTexShader}
 * with {@code RenderSystem.setShader}, and that supplier runs twice before setShader returns: once in RenderSystem
 * itself and once in Veil's handler merged into RenderSystem. Each of those walks passes only ClassUtil, GameRenderer,
 * RenderSystem and hidden lambda frames, so it always names {@link #TOKEN}.
 * <p>
 * {@link OverlayCallerTransform} marks exactly those two invocations. ForgeGui opens a window around its setShader call
 * with the supplier it passes, RenderSystem pins the token around those two {@code supplier.get()} calls when the
 * supplier is that one, and {@code ClassUtil.getCallerClassName} returns the pinned token once instead of walking.
 * The marks are static calls inside the original methods, so any walk that still happens sees the same stack as before.
 * <p>
 * Everything else walks: other suppliers and callers, deferred setShader calls, lookups nested inside the supplier after
 * the first, other threads, and every lookup while {@code METHOD_SHADER_DUMP} is on. The fields are only written on the
 * render thread.
 */
public final class OverlayCaller {
    public static final String TOKEN = "net.minecraftforge.client.gui.overlay.ForgeGui:setupOverlayRenderState";
    private static Supplier<?> bound;
    private static boolean pinned;

    private OverlayCaller() {}

    /** ForgeGui, right before its setShader call. Returns true if this call opened the window. */
    public static boolean open(Supplier<?> supplier) {
        if (bound != null || !RenderSystem.isOnRenderThread() || DarkConfig.CLIENT.METHOD_SHADER_DUMP.get()) return false;
        bound = supplier;
        return true;
    }

    /** ForgeGui, after its setShader call returns or throws. */
    public static void close(boolean opened) {
        if (!opened) return;
        bound = null;
        pinned = false;
    }

    /** RenderSystem, right before one of the two marked {@code supplier.get()} calls. */
    public static void pin(Supplier<?> supplier) {
        if (bound != null && supplier == bound && RenderSystem.isOnRenderThread()) pinned = true;
    }

    /** RenderSystem, right after that {@code supplier.get()} returns. */
    public static void unpin() {
        if (pinned && RenderSystem.isOnRenderThread()) pinned = false;
    }

    /** ClassUtil.getCallerClassName, before it walks. True at most once per pin. */
    public static boolean take() {
        if (!pinned || !RenderSystem.isOnRenderThread()) return false;
        pinned = false;
        return true;
    }
}
