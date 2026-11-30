package art.arcane.auram.launchbootstrap;

import art.arcane.auram.client.launch.LaunchProgress;
import net.minecraftforge.fml.earlydisplay.DisplayWindow;
import net.minecraftforge.fml.earlydisplay.EarlyFramebuffer;
import net.minecraftforge.fml.earlydisplay.RenderElement;
import net.minecraftforge.fml.loading.ImmediateWindowHandler;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Semaphore;
import java.util.function.IntBinaryOperator;

import static org.lwjgl.opengl.GL32C.*;

final class EarlySplash {
    private static final float[] TRACK = { 0.314F, 0.314F, 0.314F, 1F };
    private static final float[] WHITE = { 1F, 1F, 1F, 1F };
    private static final String CONNECTOR_WINDOW = "org.sinytra.connector.service.ConnectorLoaderService$1";

    private final Field provider;
    private final Field scheduler;
    private final Field frame;
    private final Field tick;
    private final Field lock;
    private final Field window;
    private volatile EarlyFramebuffer attached;
    private volatile boolean pending;
    private volatile boolean unavailable;

    EarlySplash() {
        provider = field(ImmediateWindowHandler.class, "provider");
        scheduler = field(DisplayWindow.class, "renderScheduler");
        frame = field(DisplayWindow.class, "framebuffer");
        tick = field(DisplayWindow.class, "windowTick");
        lock = field(DisplayWindow.class, "renderLock");
        window = field(DisplayWindow.class, "window");
        unavailable = provider == null || scheduler == null || frame == null
                || tick == null || lock == null || window == null;
    }

    void install() {
        if (unavailable || pending) return;
        try {
            DisplayWindow display = resolveDisplay();
            if (display == null || (attached != null && attached == frame.get(display))) return;
            var executor = (ScheduledExecutorService) scheduler.get(display);
            if (executor == null || executor.isShutdown()) return;
            pending = true;
            executor.execute(() -> attach(display));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            stop(e);
        }
    }

    private void attach(DisplayWindow display) {
        try {
            if (!LaunchProgress.earlySplashActive() || resolveDisplay() != display) return;
            var renderLock = (Semaphore) lock.get(display);
            if (!renderLock.tryAcquire()) return;
            try {
                var renderTick = (ScheduledFuture<?>) tick.get(display);
                var original = (EarlyFramebuffer) frame.get(display);
                long handle = window.getLong(display);
                if (renderTick == null || renderTick.isDone() || original == null || original == attached
                        || handle == 0L) return;
                attached = replaceFramebuffer(display, original, handle);
            } finally {
                renderLock.release();
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            stop(e);
        } finally {
            pending = false;
        }
    }

    private DisplayWindow resolveDisplay() throws ReflectiveOperationException {
        Object candidate = provider.get(null);
        // Connector delegates the early frames to the same Forge display after replacing its provider.
        if (candidate != null && CONNECTOR_WINDOW.equals(candidate.getClass().getName())) {
            Field delegate = candidate.getClass().getDeclaredField("val$original");
            delegate.setAccessible(true);
            candidate = delegate.get(candidate);
        }
        return candidate instanceof DisplayWindow display ? display : null;
    }

    private EarlyFramebuffer replaceFramebuffer(DisplayWindow display, EarlyFramebuffer original, long handle)
            throws ReflectiveOperationException {
        long previousContext = GLFW.glfwGetCurrentContext();
        GLFW.glfwMakeContextCurrent(handle);
        try {
            int draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
            int read = glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
            int activeTexture = glGetInteger(GL_ACTIVE_TEXTURE);
            glActiveTexture(GL_TEXTURE0);
            int texture = glGetInteger(GL_TEXTURE_BINDING_2D);
            EarlyFramebuffer replacement;
            try {
                Constructor<? extends EarlyFramebuffer> constructor = EarlySplashFramebuffer.constructor();
                replacement = constructor.newInstance(display.context(), (IntBinaryOperator) EarlySplash::draw);
                frame.set(display, replacement);
            } finally {
                glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
                glBindFramebuffer(GL_READ_FRAMEBUFFER, read);
                glBindTexture(GL_TEXTURE_2D, texture);
                glActiveTexture(activeTexture);
            }
            original.close();
            return replacement;
        } finally {
            GLFW.glfwMakeContextCurrent(previousContext);
        }
    }

    private static int draw(int width, int height) {
        if (width <= 0 || height <= 0) return 0;
        int thickness = Math.min(2, height);
        boolean hadScissor = glIsEnabled(GL_SCISSOR_TEST);
        try (var stack = MemoryStack.stackPush()) {
            var scissor = stack.mallocInt(4);
            glGetIntegerv(GL_SCISSOR_BOX, scissor);
            glEnable(GL_SCISSOR_TEST);
            glScissor(0, 0, width, thickness);
            glClearBufferfv(GL_COLOR, 0, TRACK);
            int right = Math.round(width * LaunchProgress.value());
            if (right > 0) {
                glScissor(0, 0, right, thickness);
                glClearBufferfv(GL_COLOR, 0, WHITE);
            }
            glScissor(scissor.get(0), scissor.get(1), scissor.get(2), scissor.get(3));
            if (!hadScissor) glDisable(GL_SCISSOR_TEST);
        }
        return 0;
    }

    private void stop(Throwable error) {
        pending = false;
        unavailable = true;
        LogManager.getLogger("Auram Launch Progress").debug("Early splash framebuffer hook unavailable", error);
    }

    private static Field field(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            return field.trySetAccessible() ? field : null;
        } catch (NoSuchFieldException | RuntimeException e) {
            return null;
        }
    }
}
