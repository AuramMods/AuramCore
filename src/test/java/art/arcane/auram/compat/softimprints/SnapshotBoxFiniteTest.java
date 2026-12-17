package art.arcane.auram.compat.softimprints;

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
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.SplittableRandom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Runs Soft Imprints' installed fromQuad and the rewritten one on the same inputs and compares the results bit for bit. */
public class SnapshotBoxFiniteTest {
    private static final String NAME = "com.nine.softimprints.core.contact.model.snapshot.ModelContactSnapshotBox";
    private static final double[] SPECIALS = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY,
            Double.longBitsToDouble(0x7ff8000000000001L), Double.longBitsToDouble(0xfff0000000000001L)};
    private static final double[] UNIT = {0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1};

    private static byte[] original;
    private static byte[] rewritten;
    private static MethodHandle installed;
    private static MethodHandle patched;
    private static RecordComponent[] installedFields;
    private static RecordComponent[] patchedFields;

    private static final class OneClass extends ClassLoader {
        OneClass(byte[] bytes) {
            super(SnapshotBoxFiniteTest.class.getClassLoader());
            defineClass(NAME, bytes, 0, bytes.length);
        }
    }

    @BeforeClass
    public static void load() throws Throwable {
        try (InputStream in = SnapshotBoxFiniteTest.class.getClassLoader().getResourceAsStream(NAME.replace('.', '/') + ".class")) {
            original = in.readAllBytes();
        }
        ClassNode node = new ClassNode();
        new ClassReader(original).accept(node, 0);
        assertTrue("the installed fromQuad should match", SnapshotBoxFinite.apply(node));
        // Written without recomputing frames or maxStack, so the verifier checks what the transform leaves behind.
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        rewritten = writer.toByteArray();
        Class<?> a = new OneClass(original).loadClass(NAME);
        Class<?> b = new OneClass(rewritten).loadClass(NAME);
        MethodType type = MethodType.methodType(a, double.class, double.class, double.class, double.class, double.class,
                double.class, double.class, double.class, double.class, double.class, double.class, double.class);
        installed = MethodHandles.publicLookup().findStatic(a, "fromQuad", type).asSpreader(double[].class, 12);
        patched = MethodHandles.publicLookup().findStatic(b, "fromQuad", type.changeReturnType(b)).asSpreader(double[].class, 12);
        installedFields = a.getRecordComponents();
        patchedFields = b.getRecordComponents();
    }

    @Test
    public void fromQuadNoLongerAllocatesAnArray() throws IOException {
        ClassNode node = new ClassNode();
        new ClassReader(rewritten).accept(node, 0);
        MethodNode fromQuad = node.methods.stream().filter(m -> m.name.equals("fromQuad")).findFirst().orElseThrow();
        int arrays = 0, scalar = 0, varargs = 0;
        for (AbstractInsnNode insn : fromQuad.instructions) {
            if (insn.getOpcode() == Opcodes.NEWARRAY) arrays++;
            if (insn instanceof MethodInsnNode call && call.name.equals("allFinite")) {
                if (call.owner.equals("art/arcane/auram/compat/softimprints/SnapshotBoxFinite")) scalar++;
                else varargs++;
            }
        }
        assertEquals(0, arrays);
        assertEquals(1, scalar);
        assertEquals(0, varargs);
    }

    @Test
    public void unfamiliarShapeIsLeftUnchanged() {
        ClassNode node = new ClassNode();
        new ClassReader(rewritten).accept(node, 0);
        assertFalse(SnapshotBoxFinite.apply(node));
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        assertTrue(Arrays.equals(rewritten, writer.toByteArray()));
    }

    @Test
    public void validAndDegenerateQuadsMatch() throws Throwable {
        same(UNIT);
        same(new double[]{1, 2, 3, 1, 2, 3, 4, 5, 6, 7, 8, 9});
        same(new double[]{0, 0, 0, 1, 1, 1, 2, 2, 2, 3, 3, 3});
        same(new double[]{0, 0, 0, 1e-9, 0, 0, 1e-9, 0, 1e-9, 0, 0, 1e-9});
        same(new double[]{5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5, 5});
        for (double scale : new double[]{Double.MAX_VALUE, Double.MAX_VALUE / 4, 1e300, 1e-300, Double.MIN_VALUE,
                Double.MIN_NORMAL, 1e154, 1e-154}) {
            double[] q = new double[12];
            for (int k = 0; k < 12; k++) q[k] = UNIT[k] * scale;
            same(q);
        }
    }

    @Test
    public void signedZerosMatch() throws Throwable {
        double[] all = new double[12];
        for (int i = 0; i < 12; i++) {
            double[] q = UNIT.clone();
            if (q[i] == 0) q[i] = -0.0;
            same(q);
            all[i] = UNIT[i] == 0 ? -0.0 : UNIT[i];
        }
        same(all);
    }

    @Test
    public void nonFiniteCoordinatesMatch() throws Throwable {
        for (int i = 0; i < 12; i++) {
            for (double special : SPECIALS) {
                double[] q = UNIT.clone();
                q[i] = special;
                same(q);
            }
            for (int j = 0; j < 12; j++) {
                double[] q = UNIT.clone();
                q[i] = Double.NaN;
                q[j] = Double.POSITIVE_INFINITY;
                same(q);
            }
        }
    }

    @Test
    public void randomQuadsMatch() throws Throwable {
        SplittableRandom random = new SplittableRandom(158);
        for (int n = 0; n < 200_000; n++) {
            double[] q = new double[12];
            for (int k = 0; k < 12; k++) {
                int pick = random.nextInt(100);
                if (pick == 0) q[k] = SPECIALS[random.nextInt(SPECIALS.length)];
                else if (pick == 1) q[k] = random.nextBoolean() ? 0.0 : -0.0;
                else if (pick < 6) q[k] = q[Math.max(0, k - 3)];
                else q[k] = (random.nextDouble() - 0.5) * (random.nextBoolean() ? 4 : 6.0e7);
            }
            same(q);
        }
    }

    private static void same(double[] quad) throws Throwable {
        Object expected = installed.invoke(quad.clone());
        Object actual = patched.invoke(quad.clone());
        String input = Arrays.toString(quad);
        assertEquals("null result for " + input, expected == null, actual == null);
        if (expected == null) return;
        for (int i = 0; i < installedFields.length; i++) {
            long want = Double.doubleToRawLongBits((double) installedFields[i].getAccessor().invoke(expected));
            long got = Double.doubleToRawLongBits((double) patchedFields[i].getAccessor().invoke(actual));
            assertEquals(installedFields[i].getName() + " for " + input, want, got);
        }
    }
}
