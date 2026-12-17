package art.arcane.auram.compat.lucent;

import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.BasicVerifier;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Runs the transform on the real Lucent 1.5.5 {@code DynamicLightingEngine} bytes the pack ships. */
public class VisibilityOrderTest {
    private static final String LAMBDA = "lambda$getEntityLightLevel$6";

    @Test
    public void replacesOnlyTheRayDistanceAndSkyBlock() throws Exception {
        ClassNode engine = engine();
        List<String> before = describe(lambda(engine));
        assertEquals(61, before.size());

        assertEquals(1, VisibilityOrder.apply(engine));

        List<String> after = describe(lambda(engine));
        List<String> expected = new ArrayList<>(before.subList(0, VisibilityOrder.BLOCK_START));
        expected.add("INVOKESTATIC " + VisibilityOrder.ENGINE + ".level()Lnet/minecraft/world/level/Level;");
        expected.add("INVOKESTATIC " + VisibilityOrder.ENGINE + ".playerPos()Lnet/minecraft/world/phys/Vec3;");
        expected.add("ALOAD 0");
        expected.add("ALOAD 1");
        expected.add("ALOAD 4");
        expected.add("INVOKESTATIC " + VisibilityOrder.HELPER + ".visible" + VisibilityOrder.HELPER_DESC);
        expected.add("ISTORE 3");
        expected.addAll(before.subList(VisibilityOrder.BLOCK_END + 1, before.size()));
        // The through-walls guard and the final !visible branch now land on the shifted instructions.
        expected.set(7, "IFNE ->21");
        expected.set(22, "IFNE ->25");
        expected.set(24, "GOTO ->26");
        assertEquals(expected, after);
    }

    @Test
    public void keepsTheGuardAndTheSingleSourceResolution() throws Exception {
        ClassNode engine = engine();
        VisibilityOrder.apply(engine);
        List<String> code = describe(lambda(engine));

        assertEquals("GETFIELD com/legacy/lucent/core/LucentConfig$ClientConfig.seeThroughWalls"
                + ":Lnet/minecraftforge/common/ForgeConfigSpec$BooleanValue;", code.get(1));
        assertEquals(1, code.stream().filter(line -> line.contains(".applyForEntity(")).count());
        assertEquals(0, code.stream().filter(line -> line.contains("ClipContext")).count());
        assertEquals(0, code.stream().filter(line -> line.contains("LightLayer")).count());
        assertEquals(List.of("ILOAD 3", "IFNE ->25", "ICONST_1", "GOTO ->26", "ICONST_0", "IRETURN"),
                code.subList(code.size() - 6, code.size()));
    }

    @Test
    public void rewrittenLambdaVerifiesAndWrites() throws Exception {
        ClassNode engine = engine();
        VisibilityOrder.apply(engine);
        new Analyzer<BasicValue>(new BasicVerifier()).analyze(engine.name, lambda(engine));

        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override
            protected String getCommonSuperClass(String first, String second) {
                return "java/lang/Object";
            }
        };
        engine.accept(writer);
        ClassNode reread = new ClassNode();
        new ClassReader(writer.toByteArray()).accept(reread, 0);
        assertEquals(describe(lambda(engine)), describe(lambda(reread)));
    }

    @Test
    public void helperMatchesTheCalledDescriptor() throws Exception {
        ClassNode helper = read(VisibilityOrder.HELPER);
        MethodNode visible = helper.methods.stream().filter(method -> method.name.equals("visible")).findFirst().orElseThrow();
        assertEquals(VisibilityOrder.HELPER_DESC, visible.desc);
        assertEquals(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, visible.access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC));
    }

    @Test
    public void leavesAChangedThresholdUnchanged() throws Exception {
        ClassNode engine = engine();
        MethodNode lambda = lambda(engine);
        for (AbstractInsnNode node : lambda.instructions) {
            if (node instanceof LdcInsnNode ldc && Double.valueOf(24.0D).equals(ldc.cst)) ldc.cst = 16.0D;
        }
        List<String> before = describe(lambda);
        assertEquals(0, VisibilityOrder.apply(engine));
        assertEquals(before, describe(lambda));
    }

    @Test
    public void leavesAChangedBranchUnchanged() throws Exception {
        ClassNode engine = engine();
        MethodNode lambda = lambda(engine);
        List<AbstractInsnNode> code = code(lambda);
        JumpInsnNode afterRay = (JumpInsnNode) code.get(38);
        afterRay.label = ((JumpInsnNode) code.get(45)).label;
        List<String> before = describe(lambda);
        assertEquals(0, VisibilityOrder.apply(engine));
        assertEquals(before, describe(lambda));
    }

    @Test
    public void secondPassFindsNothingToRewrite() throws Exception {
        ClassNode engine = engine();
        assertEquals(1, VisibilityOrder.apply(engine));
        List<String> once = describe(lambda(engine));
        assertEquals(0, VisibilityOrder.apply(engine));
        assertEquals(once, describe(lambda(engine)));
    }

    private static ClassNode engine() throws IOException {
        return read(VisibilityOrder.ENGINE);
    }

    private static ClassNode read(String name) throws IOException {
        try (InputStream in = VisibilityOrderTest.class.getClassLoader().getResourceAsStream(name + ".class")) {
            assertNotNull(name, in);
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        }
    }

    private static MethodNode lambda(ClassNode engine) {
        MethodNode lambda = engine.methods.stream()
                .filter(method -> method.name.equals(LAMBDA) && method.desc.equals(VisibilityOrder.LAMBDA_DESC))
                .findFirst().orElseThrow();
        assertTrue((lambda.access & Opcodes.ACC_STATIC) != 0);
        return lambda;
    }

    private static List<AbstractInsnNode> code(MethodNode method) {
        List<AbstractInsnNode> code = new ArrayList<>();
        for (AbstractInsnNode node : method.instructions) {
            if (node.getOpcode() >= 0) code.add(node);
        }
        return code;
    }

    /** One line per real instruction; jumps name the index of the instruction they land on. */
    private static List<String> describe(MethodNode method) {
        List<AbstractInsnNode> code = code(method);
        List<String> lines = new ArrayList<>();
        for (AbstractInsnNode node : code) {
            String op = org.objectweb.asm.util.Printer.OPCODES[node.getOpcode()];
            if (node instanceof MethodInsnNode call) {
                lines.add(op + " " + call.owner + "." + call.name + call.desc);
            } else if (node instanceof FieldInsnNode field) {
                lines.add(op + " " + field.owner + "." + field.name + ":" + field.desc);
            } else if (node instanceof VarInsnNode local) {
                lines.add(op + " " + local.var);
            } else if (node instanceof TypeInsnNode type) {
                lines.add(op + " " + type.desc);
            } else if (node instanceof LdcInsnNode ldc) {
                lines.add(op + " " + ldc.cst);
            } else if (node instanceof IntInsnNode push) {
                lines.add(op + " " + push.operand);
            } else if (node instanceof JumpInsnNode jump) {
                AbstractInsnNode landing = jump.label;
                while (landing.getOpcode() < 0) landing = landing.getNext();
                lines.add(op + " ->" + code.indexOf(landing));
            } else {
                lines.add(op);
            }
        }
        return lines;
    }
}
