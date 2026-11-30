package art.arcane.auram.client.launch;

import net.minecraftforge.fml.earlydisplay.DisplayWindow;
import net.minecraftforge.fml.earlydisplay.ElementShader;
import net.minecraftforge.fml.earlydisplay.QuadHelper;
import net.minecraftforge.fml.earlydisplay.RenderElement;
import net.minecraftforge.fml.earlydisplay.SimpleBufferBuilder;
import net.minecraftforge.fml.loading.ImmediateWindowHandler;
import org.apache.logging.log4j.LogManager;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Semaphore;
import java.util.function.DoubleSupplier;

final class ForgeEarlyLaunchBar {
    private ForgeEarlyLaunchBar() {}

    /** The early window is already running before game mixins load. Append a native element under its renderer lock. */
    static boolean tryInstall(DoubleSupplier progress) {
        try {
            Object provider = field(ImmediateWindowHandler.class, "provider").get(null);
            if (provider == null) return false;
            if (!(provider instanceof DisplayWindow)) return true;

            var lock = (Semaphore) field(DisplayWindow.class, "renderLock").get(provider);
            if (!lock.tryAcquire()) return false;
            try {
                // Forge cancels this task before transferring the framebuffer to the Minecraft render thread.
                var renderTask = (ScheduledFuture<?>) field(DisplayWindow.class, "windowTick").get(provider);
                if (renderTask == null) return false;
                if (renderTask.isDone()) return true;
                Field elementsField = field(DisplayWindow.class, "elements");
                var elements = (List<?>) elementsField.get(provider);
                if (elements == null) return false;
                var withBar = new ArrayList<Object>(elements);
                withBar.add(element(progress));
                elementsField.set(provider, withBar);
                return true;
            } finally {
                lock.release();
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LogManager.getLogger("Auram Launch Progress").debug("Early splash bar unavailable", e);
            // The game splash can still render the estimator.
            return true;
        }
    }

    static RenderElement element(DoubleSupplier progress) throws ReflectiveOperationException {
        ClassLoader loader = RenderElement.class.getClassLoader();
        String name = RenderElement.class.getName();
        Class<?> renderer = Class.forName(name + "$Renderer", false, loader);
        Class<?> initializer = Class.forName(name + "$Initializer", false, loader);
        Object draw = Proxy.newProxyInstance(loader, new Class<?>[] { renderer }, (proxy, method, args) -> {
            render((SimpleBufferBuilder) args[0], (RenderElement.DisplayContext) args[1], progress.getAsDouble());
            return null;
        });
        Object factory = Proxy.newProxyInstance(loader, new Class<?>[] { initializer }, (proxy, method, args) -> draw);
        return RenderElement.class.getConstructor(initializer).newInstance(factory);
    }

    private static void render(SimpleBufferBuilder buffer, RenderElement.DisplayContext context, double progress) {
        int width = (int) Math.round(context.scaledWidth() * progress);
        if (width <= 0) return;
        int bottom = context.scaledHeight();
        context.elementShader().updateTextureUniform(0);
        context.elementShader().updateRenderTypeUniform(ElementShader.RenderType.BAR);
        buffer.begin(SimpleBufferBuilder.Format.POS_TEX_COLOR, SimpleBufferBuilder.Mode.QUADS);
        QuadHelper.loadQuad(buffer, 0, width, bottom - 2, bottom, 0, 0, 0, 0, 0xFFFFFFFF);
        buffer.draw();
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
