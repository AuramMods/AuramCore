package art.arcane.auram.compat.oculus;

import de.odysseus.ithaka.digraph.Digraph;
import de.odysseus.ithaka.digraph.MapDigraph;
import org.junit.BeforeClass;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Runs Oculus 1.8.0's own {@code GraphTranslucencyRenderOrderManager.getRenderOrder} as shipped and with its two
 * calls redirected to {@link TranslucencyOrder}, the way {@code RenderOrderMixin} redirects them, and compares the
 * exact ordered layers for the same groups.
 */
public class TranslucencyOrderTest {
    private static final String MANAGER = "net.irisshaders.batchedentityrendering.impl.ordering.GraphTranslucencyRenderOrderManager";
    private static final String TYPE = "net.irisshaders.batchedentityrendering.impl.TransparencyType";
    private static final String HELPER = TranslucencyOrder.class.getName().replace('.', '/');
    private static final String RENDER_TYPE = "net.minecraft.client.renderer.RenderType";
    private static final String ORDER_MANAGER = "net.irisshaders.batchedentityrendering.impl.ordering.RenderOrderManager";

    private static Constructor<?> shipped;
    private static Constructor<?> redirected;
    private static Enum<?>[] types;
    private static int redirects;

    @BeforeClass
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void load() throws Exception {
        byte[] bytes = read(MANAGER);
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        for (MethodNode method : node.methods) {
            if (!method.name.equals("getRenderOrder")) continue;
            for (AbstractInsnNode insn : method.instructions) {
                if (!(insn instanceof MethodInsnNode call)) continue;
                if (call.name.equals("getFeedbackArcSet") && call.owner.endsWith("/FeedbackArcSetProvider")) {
                    method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "feedbackArcSet",
                            "(L" + call.owner + ";" + call.desc.substring(1), false));
                    redirects++;
                } else if (call.name.equals("toposort") && call.owner.equals("de/odysseus/ithaka/digraph/Digraphs")) {
                    method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "toposort", call.desc, false));
                    redirects++;
                }
            }
        }
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);

        // Minecraft can't bootstrap here, so RenderType is an inert stub shared by both copies of the manager.
        Defining stubs = new Defining(TranslucencyOrderTest.class.getClassLoader(),
                Map.of(RENDER_TYPE, renderTypeStub(), ORDER_MANAGER, read(ORDER_MANAGER)));
        shipped = new Defining(stubs, Map.of(MANAGER, bytes)).loadClass(MANAGER).getDeclaredConstructor();
        redirected = new Defining(stubs, Map.of(MANAGER, writer.toByteArray())).loadClass(MANAGER).getDeclaredConstructor();
        types = (Enum<?>[]) ((Class<? extends Enum>) Class.forName(TYPE)).getEnumConstants();
        Constructor<?> layer = stubs.loadClass(RENDER_TYPE).getConstructor();
        for (int i = 0; i < VERTICES.length; i++) VERTICES[i] = layer.newInstance();
    }

    @Test
    public void bothCallsAreRedirected() {
        assertEquals(2, redirects);
    }

    @Test
    public void namedShapesKeepTheirExactOrder() throws Exception {
        List<Function<Random, MapDigraph<Object>>> shapes = List.of(
                random -> new MapDigraph<>(),
                random -> graph(1, new int[0][]),
                random -> graph(1, new int[][]{{0, 0}}),
                random -> graph(2, new int[0][]),
                random -> graph(2, new int[][]{{0, 1}}),
                random -> graph(2, new int[][]{{1, 0}, {0, 1}}),
                random -> graph(3, new int[][]{{0, 1}, {1, 2}, {2, 0}}),
                random -> graph(58, new int[0][]));
        // Every type gets every shape in turn, alongside the others, so mixed empty, singleton and cyclic groups meet.
        for (int offset = 0; offset < shapes.size(); offset++) {
            List<Function<Random, MapDigraph<Object>>> plan = new ArrayList<>();
            for (int type = 0; type < types.length; type++) plan.add(shapes.get((offset + type) % shapes.size()));
            compare(plan, new Random(offset));
        }
    }

    @Test
    public void randomGroupsKeepTheirExactOrder() throws Exception {
        Random seeds = new Random(120);
        for (int trial = 0; trial < 4_000; trial++) {
            List<Function<Random, MapDigraph<Object>>> plan = new ArrayList<>();
            for (int type = 0; type < types.length; type++) {
                int vertices = switch (seeds.nextInt(5)) {
                    case 0 -> 0;
                    case 1, 2 -> 1;
                    case 3 -> 2 + seeds.nextInt(4);
                    default -> 6 + seeds.nextInt(55);
                };
                // Large groups stay sparse; the exact feedback arc set is exponential in dense cycles.
                double density = seeds.nextInt(3) == 0 ? 0 : seeds.nextDouble() * (vertices > 8 ? 0.04 : 0.3);
                plan.add(random -> randomGraph(random, vertices, density));
            }
            compare(plan, new Random(seeds.nextLong()));
        }
    }

    @Test
    public void edgelessSingletonsSkipBothAlgorithms() throws Exception {
        List<Function<Random, MapDigraph<Object>>> plan = new ArrayList<>();
        for (int type = 0; type < types.length; type++) plan.add(random -> graph(1, new int[0][]));
        long original = bytesPerOrder(shipped, plan);
        long skipped = bytesPerOrder(redirected, plan);
        System.out.printf("getRenderOrder over %d edgeless singletons: shipped %d B, redirected %d B%n", types.length, original, skipped);
        assertTrue("redirected " + skipped + " B vs shipped " + original + " B", skipped < original);
    }

    private static void compare(List<Function<Random, MapDigraph<Object>>> plan, Random random) throws Exception {
        long seed = random.nextLong();
        List<?> expected = order(shipped, plan, new Random(seed));
        List<?> actual = order(redirected, plan, new Random(seed));
        assertEquals(expected.size(), actual.size());
        for (int i = 0; i < expected.size(); i++) assertTrue("layer " + i, expected.get(i) == actual.get(i));
    }

    /** Builds the groups from shared vertex objects so identity can be compared across the two managers. */
    private static List<?> order(Constructor<?> constructor, List<Function<Random, MapDigraph<Object>>> plan, Random random) throws Exception {
        Object manager = constructor.newInstance();
        Map<Object, Digraph<Object>> groups = groups(manager);
        for (int type = 0; type < types.length; type++) groups.put(types[type], plan.get(type).apply(random));
        return (List<?>) manager.getClass().getMethod("getRenderOrder").invoke(manager);
    }

    private static long bytesPerOrder(Constructor<?> constructor, List<Function<Random, MapDigraph<Object>>> plan) throws Exception {
        com.sun.management.ThreadMXBean threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        Object manager = constructor.newInstance();
        Map<Object, Digraph<Object>> groups = groups(manager);
        for (int type = 0; type < types.length; type++) groups.put(types[type], plan.get(type).apply(null));
        Method getRenderOrder = manager.getClass().getMethod("getRenderOrder");
        int calls = 100_000;
        for (int i = 0; i < calls; i++) getRenderOrder.invoke(manager);
        long thread = Thread.currentThread().getId();
        long start = threads.getThreadAllocatedBytes(thread);
        for (int i = 0; i < calls; i++) getRenderOrder.invoke(manager);
        return (threads.getThreadAllocatedBytes(thread) - start) / calls;
    }

    @SuppressWarnings("unchecked")
    private static Map<Object, Digraph<Object>> groups(Object manager) throws Exception {
        Field field = manager.getClass().getDeclaredField("types");
        field.setAccessible(true);
        return (EnumMap) field.get(manager);
    }

    private static final Object[] VERTICES = new Object[80];

    /** {@code public class net.minecraft.client.renderer.RenderType} with only a public no-argument constructor. */
    private static byte[] renderTypeStub() {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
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

    /** Defines the given classes itself and delegates everything else to its parent. */
    private static final class Defining extends ClassLoader {
        private final Map<String, byte[]> classes;

        Defining(ClassLoader parent, Map<String, byte[]> classes) {
            super(parent);
            this.classes = classes;
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                byte[] bytes = classes.get(name);
                if (bytes == null) return super.loadClass(name, resolve);
                Class<?> type = findLoadedClass(name);
                if (type == null) type = defineClass(name, bytes, 0, bytes.length);
                if (resolve) resolveClass(type);
                return type;
            }
        }
    }

    private static MapDigraph<Object> graph(int vertices, int[][] edges) {
        MapDigraph<Object> graph = new MapDigraph<>();
        for (int i = 0; i < vertices; i++) graph.add(VERTICES[i]);
        for (int[] edge : edges) graph.put(VERTICES[edge[0]], VERTICES[edge[1]], 1);
        return graph;
    }

    private static MapDigraph<Object> randomGraph(Random random, int vertices, double density) {
        MapDigraph<Object> graph = new MapDigraph<>();
        int offset = random.nextInt(VERTICES.length - vertices + 1);
        for (int i = 0; i < vertices; i++) graph.add(VERTICES[offset + i]);
        for (int from = 0; from < vertices; from++) {
            for (int to = 0; to < vertices; to++) {
                if (random.nextDouble() < density) graph.put(VERTICES[offset + from], VERTICES[offset + to], 1 + random.nextInt(3));
            }
        }
        return graph;
    }

    private static byte[] read(String className) throws IOException {
        try (InputStream in = TranslucencyOrderTest.class.getClassLoader().getResourceAsStream(className.replace('.', '/') + ".class")) {
            return in.readAllBytes();
        }
    }
}
