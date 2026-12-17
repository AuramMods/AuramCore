package art.arcane.auram.compat.citadel;

import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.EventBus;
import net.minecraftforge.eventbus.ListenerList;
import net.minecraftforge.eventbus.api.BusBuilder;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * Runs Citadel 2.6.2's own handler bytecode as shipped and as rewritten by {@link FluidLayerEventSkip} against
 * Forge's real {@link MinecraftForge#EVENT_BUS}. Checks that both return the same render type, reach the same
 * listeners and throw the same exceptions.
 * <p>
 * Minecraft can't bootstrap in a unit test, so {@code RenderType} can't be initialised. The handler, Citadel's
 * event and {@link FluidLayerEvents} are therefore loaded together beside an inert {@code RenderType} stub. The
 * handler only passes render types through, so the stub is enough. The event bus and Mixin callback are the real
 * classes.
 */
public class FluidLayerEventSkipTest {
    private static final String HANDLER_CLASS = "com.github.alexthe666.citadel.mixin.client.ItemBlockRenderTypesMixin";
    private static final String REWRITTEN_CLASS = HANDLER_CLASS + "Rewritten";
    private static final String EVENT_CLASS = "com.github.alexthe666.citadel.client.event.EventGetFluidRenderType";
    private static final String RENDER_TYPE = "net.minecraft.client.renderer.RenderType";
    private static final String HANDLER = "citadel_getFluidRenderLayer";
    private static final int CALLS = 200_000;
    private static final AtomicInteger CONSTRUCTED = new AtomicInteger();

    private static Method original;
    private static Method rewritten;
    private static Class<? extends Event> event;
    private static Method unobserved;
    private static Method busId;
    private static Class<? extends Event> probe;
    private static Method setRenderType;
    private static Object water;
    private static Object lava;
    private static Object changed;
    private final List<Object> registered = new ArrayList<>();

    @BeforeClass
    @SuppressWarnings("unchecked")
    public static void load() throws Exception {
        byte[] shipped = read(HANDLER_CLASS);
        ClassNode node = node(shipped);
        assertEquals(1, FluidLayerEventSkip.apply(node));
        node.name = REWRITTEN_CLASS.replace('.', '/');
        // ModLauncher recomputes frames for mixed classes; do the same here.
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        node.accept(writer);

        Map<String, byte[]> classes = new HashMap<>();
        classes.put(RENDER_TYPE, renderTypeStub());
        classes.put(EVENT_CLASS, countingConstructions(read(EVENT_CLASS)));
        classes.put(FluidLayerEvents.class.getName(), read(FluidLayerEvents.class.getName()));
        classes.put(FluidLayerEvents.Probe.class.getName(), read(FluidLayerEvents.Probe.class.getName()));
        classes.put(HANDLER_CLASS, shipped);
        classes.put(REWRITTEN_CLASS, writer.toByteArray());
        Isolated loader = new Isolated(classes);

        Class<?> renderType = loader.loadClass(RENDER_TYPE);
        event = (Class<? extends Event>) loader.loadClass(EVENT_CLASS);
        original = handler(loader.loadClass(HANDLER_CLASS));
        rewritten = handler(loader.loadClass(REWRITTEN_CLASS));
        Class<?> gate = loader.loadClass(FluidLayerEvents.class.getName());
        unobserved = gate.getMethod("unobserved");
        busId = gate.getDeclaredMethod("busId", IEventBus.class);
        busId.setAccessible(true);
        probe = (Class<? extends Event>) loader.loadClass(FluidLayerEvents.Probe.class.getName());
        setRenderType = event.getMethod("setRenderType", renderType);
        water = renderType.getConstructor().newInstance();
        lava = renderType.getConstructor().newInstance();
        changed = renderType.getConstructor().newInstance();

        // Without ModLauncher's event transformer, registration needs the list created from an instance first.
        event.getConstructor(FluidState.class, renderType).newInstance(null, null).getListenerList();
        MinecraftForge.EVENT_BUS.start();
    }

    @After
    public void unregister() {
        for (Object listener : registered) MinecraftForge.EVENT_BUS.unregister(listener);
        registered.clear();
        MinecraftForge.EVENT_BUS.start();
    }

    @Test
    public void unobservedLookupsKeepTheirLayerWithoutAllocating() throws Exception {
        for (Object layer : new Object[]{water, lava, null}) {
            assertSame(layer, run(original, layer));
            assertSame(layer, run(rewritten, layer));
        }
        assertTrue(unobserved());
        assertEquals(CALLS, eventsPerCalls(original));
        assertEquals(0, eventsPerCalls(rewritten));
        double skipped = bytesPerCall(rewritten);
        System.out.printf("Citadel fluid layer lookup, %d calls: shipped built %d events, rewritten built 0 and allocated %.2f B/call%n",
                CALLS, CALLS, skipped);
        assertTrue("rewritten handler allocated " + skipped + " B/call", skipped < 1);
    }

    @Test
    public void exactListenerResultsMatch() throws Exception {
        for (Event.Result result : Event.Result.values()) {
            listen(event, fluid -> {
                change(fluid);
                fluid.setResult(result);
            });
            assertFalse(unobserved());
            for (Object layer : new Object[]{water, lava}) {
                Object expected = result == Event.Result.ALLOW ? changed : layer;
                assertSame(result + " " + layer, expected, run(original, layer));
                assertSame(result + " " + layer, expected, run(rewritten, layer));
            }
            unregister();
        }
    }

    @Test
    public void genericListenersSeeEveryLookup() throws Exception {
        AtomicInteger seen = new AtomicInteger();
        listen(Event.class, any -> {
            if (!event.isInstance(any)) return;
            seen.incrementAndGet();
            change(any);
            any.setResult(Event.Result.ALLOW);
        });
        assertFalse(unobserved());
        assertSame(changed, run(original, water));
        assertSame(changed, run(rewritten, water));
        assertEquals(2, seen.get());
    }

    @Test
    public void lateListenersAreSeenAndRemovalIsHonoured() throws Exception {
        assertSame(water, run(rewritten, water));
        assertTrue(unobserved());
        AtomicInteger seen = new AtomicInteger();
        listen(event, fluid -> {
            seen.incrementAndGet();
            change(fluid);
            fluid.setResult(Event.Result.ALLOW);
        });
        assertSame(changed, run(original, water));
        assertSame(changed, run(rewritten, water));
        assertEquals(2, seen.get());
        assertEquals(CALLS, eventsPerCalls(rewritten));
        assertEquals(2 + CALLS, seen.get());
        unregister();
        assertTrue(unobserved());
        assertSame(water, run(original, water));
        assertSame(water, run(rewritten, water));
        assertEquals(2 + CALLS, seen.get());
        assertEquals(0, eventsPerCalls(rewritten));
    }

    @Test
    public void listenerExceptionsMatch() throws Exception {
        listen(event, fluid -> {
            change(fluid);
            fluid.setResult(Event.Result.ALLOW);
            throw new IllegalStateException("listener failed");
        });
        Throwable shipped = failure(original, water);
        Throwable skipped = failure(rewritten, water);
        assertEquals(IllegalStateException.class, shipped.getClass());
        assertEquals(shipped.getClass(), skipped.getClass());
        assertEquals("listener failed", shipped.getMessage());
        assertEquals(shipped.getMessage(), skipped.getMessage());
    }

    @Test
    public void stoppedBusDispatchesNothingOnEitherPath() throws Exception {
        AtomicInteger seen = new AtomicInteger();
        listen(event, fluid -> {
            seen.incrementAndGet();
            change(fluid);
            fluid.setResult(Event.Result.ALLOW);
        });
        MinecraftForge.EVENT_BUS.shutdown();
        assertSame(water, run(original, water));
        assertSame(water, run(rewritten, water));
        assertEquals(0, seen.get());
    }

    @Test
    public void busIdMatchesTheBusAndLeavesNoListener() throws Exception {
        Field id = EventBus.class.getDeclaredField("busID");
        id.setAccessible(true);
        List<IEventBus> buses = new ArrayList<>(List.of(MinecraftForge.EVENT_BUS));
        for (int i = 0; i < 3; i++) buses.add(BusBuilder.builder().build());
        ListenerList probes = probe.getConstructor().newInstance().getListenerList();
        for (IEventBus bus : buses) {
            int expected = id.getInt(bus);
            int before = probes.getListeners(expected).length;
            assertEquals(expected, busId.invoke(null, bus));
            assertEquals(before, probes.getListeners(expected).length);
        }
    }

    @Test
    public void wrappedBusesAreNeverSkipped() throws Exception {
        IEventBus bus = MinecraftForge.EVENT_BUS;
        IEventBus wrapped = (IEventBus) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{IEventBus.class},
                (proxy, method, args) -> method.invoke(bus, args));
        assertEquals(-1, busId.invoke(null, wrapped));
    }

    @Test
    public void otherShapesAreLeftUnchanged() throws Exception {
        ClassNode changedBody = node(read(HANDLER_CLASS));
        for (MethodNode method : changedBody.methods) {
            if (method.name.equals(HANDLER)) method.instructions.insert(new InsnNode(Opcodes.NOP));
        }
        byte[] before = bytes(changedBody);
        assertEquals(0, FluidLayerEventSkip.apply(changedBody));
        assertArrayEquals(before, bytes(changedBody));

        ClassNode unrelated = node(read(FluidLayerEvents.class.getName()));
        byte[] unrelatedBefore = bytes(unrelated);
        assertEquals(0, FluidLayerEventSkip.apply(unrelated));
        assertArrayEquals(unrelatedBefore, bytes(unrelated));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void listen(Class<? extends Event> type, Consumer<Event> listener) {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, (Class) type, (Consumer) listener);
        registered.add(listener);
    }

    private static void change(Event fluid) {
        try {
            setRenderType.invoke(fluid, changed);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static boolean unobserved() throws Exception {
        return (boolean) unobserved.invoke(null);
    }

    private static Object run(Method handler, Object layer) throws Exception {
        CallbackInfoReturnable<Object> callback = new CallbackInfoReturnable<>("getRenderLayer", true, layer);
        try {
            handler.invoke(null, null, callback);
        } catch (InvocationTargetException e) {
            throw (Exception) e.getCause();
        }
        return callback.getReturnValue();
    }

    private static Throwable failure(Method handler, Object layer) {
        try {
            run(handler, layer);
        } catch (Throwable thrown) {
            return thrown;
        }
        throw new AssertionError("expected the listener's exception");
    }

    /** Calls {@code handler} {@link #CALLS} times and returns how many Citadel events were constructed. */
    private static int eventsPerCalls(Method handler) throws Exception {
        CallbackInfoReturnable<Object> callback = new CallbackInfoReturnable<>("getRenderLayer", true, water);
        Object[] args = {null, callback};
        int start = CONSTRUCTED.get();
        for (int i = 0; i < CALLS; i++) handler.invoke(null, args);
        return CONSTRUCTED.get() - start;
    }

    /** Called first thing in every constructor of the isolated copy of Citadel's event. */
    public static void constructed() {
        CONSTRUCTED.incrementAndGet();
    }

    private static byte[] countingConstructions(byte[] event) {
        ClassNode node = node(event);
        for (MethodNode method : node.methods) {
            if (!method.name.equals("<init>")) continue;
            method.instructions.insert(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    FluidLayerEventSkipTest.class.getName().replace('.', '/'), "constructed", "()V", false));
        }
        return bytes(node);
    }

    private static double bytesPerCall(Method handler) throws Exception {
        com.sun.management.ThreadMXBean threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        CallbackInfoReturnable<Object> callback = new CallbackInfoReturnable<>("getRenderLayer", true, water);
        Object[] args = {null, callback};
        for (int i = 0; i < CALLS; i++) handler.invoke(null, args);
        long thread = Thread.currentThread().getId();
        long start = threads.getThreadAllocatedBytes(thread);
        for (int i = 0; i < CALLS; i++) handler.invoke(null, args);
        long allocated = threads.getThreadAllocatedBytes(thread) - start;
        assertSame(water, callback.getReturnValue());
        return allocated / (double) CALLS;
    }

    private static Method handler(Class<?> type) throws Exception {
        Method method = type.getDeclaredMethod(HANDLER, FluidState.class, CallbackInfoReturnable.class);
        method.setAccessible(true);
        return method;
    }

    /** {@code public class net.minecraft.client.renderer.RenderType} with only a public no-argument constructor. */
    private static byte[] renderTypeStub() {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, RENDER_TYPE.replace('.', '/'), null, "java/lang/Object", null);
        var init = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(0, 0);
        init.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static byte[] read(String className) throws IOException {
        try (InputStream in = FluidLayerEventSkipTest.class.getClassLoader().getResourceAsStream(className.replace('.', '/') + ".class")) {
            assertNotNull(className, in);
            return in.readAllBytes();
        }
    }

    private static ClassNode node(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static byte[] bytes(ClassNode node) {
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    /** Defines the given classes itself and delegates everything else to the test class loader. */
    private static final class Isolated extends ClassLoader {
        private final Map<String, byte[]> classes;

        Isolated(Map<String, byte[]> classes) {
            super(FluidLayerEventSkipTest.class.getClassLoader());
            this.classes = classes;
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> type = findLoadedClass(name);
                if (type == null) {
                    byte[] bytes = classes.get(name);
                    if (bytes == null) return super.loadClass(name, resolve);
                    type = defineClass(name, bytes, 0, bytes.length);
                }
                if (resolve) resolveClass(type);
                return type;
            }
        }
    }
}
