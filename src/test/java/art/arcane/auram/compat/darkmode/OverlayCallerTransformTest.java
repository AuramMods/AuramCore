package art.arcane.auram.compat.darkmode;

import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * Runs the transforms on Forge's {@code ForgeGui} and Minecraft's {@code RenderSystem} from the build classpath and
 * on the real Dark Mode Everywhere 1.2.5 {@code ClassUtil} bytes the pack ships. Veil isn't on the build classpath,
 * so its merged handler is rebuilt from the six instructions Veil 1.0.0.296's {@code RenderSystemMixin.setShader}
 * compiles to.
 */
public class OverlayCallerTransformTest {
    private static final String C = OverlayCallerTransform.CALLER;
    private static final String RS = "com/mojang/blaze3d/systems/RenderSystem";
    private static final String SUPPLIER = "java/util/function/Supplier";
    private static final String CALLBACK = "org/spongepowered/asm/mixin/injection/callback/CallbackInfo";
    private static final String VEIL_HANDLER = "handler$zzb000$veil$setShader";

    @Test
    public void forgeGuiOpensAndClosesAroundItsBindOnly() throws Exception {
        ClassNode gui = read("net/minecraftforge/client/gui/overlay/ForgeGui");
        MethodNode setup = method(gui, "setupOverlayRenderState", "(ZZ)V");
        List<String> before = describe(setup);
        assertEquals(19, before.size());
        int opened = setup.maxLocals;

        assertTrue(OverlayCallerTransform.markWindow(gui));

        List<String> expected = new ArrayList<>(before.subList(0, 17));
        expected.add("DUP");
        expected.add("INVOKESTATIC " + C + ".open(Ljava/util/function/Supplier;)Z");
        expected.add("ISTORE " + opened);
        expected.add("INVOKESTATIC " + RS + ".setShader(Ljava/util/function/Supplier;)V");
        expected.add("ILOAD " + opened);
        expected.add("INVOKESTATIC " + C + ".close(Z)V");
        expected.add("RETURN");
        expected.add("ILOAD " + opened);
        expected.add("INVOKESTATIC " + C + ".close(Z)V");
        expected.add("ATHROW");
        assertEquals(expected, describe(setup));

        List<AbstractInsnNode> code = code(setup);
        assertEquals(1, setup.tryCatchBlocks.size());
        TryCatchBlockNode guard = setup.tryCatchBlocks.get(0);
        assertNull(guard.type);
        assertSame(code.get(20), landing(guard.start));
        assertSame(code.get(21), landing(guard.end));
        assertSame(code.get(24), landing(guard.handler));
        assertEquals(opened + 1, setup.maxLocals);
        verifiesAndWrites(gui, setup);
    }

    @Test
    public void forgeGuiWithAnotherSupplierIsLeftUnchanged() throws Exception {
        ClassNode gui = read("net/minecraftforge/client/gui/overlay/ForgeGui");
        MethodNode setup = method(gui, "setupOverlayRenderState", "(ZZ)V");
        InvokeDynamicInsnNode bind = (InvokeDynamicInsnNode) code(setup).get(16);
        Handle impl = (Handle) bind.bsmArgs[1];
        bind.bsmArgs[1] = new Handle(impl.getTag(), impl.getOwner(), "getPositionTexColorShader", impl.getDesc(), impl.isInterface());
        List<String> before = describe(setup);

        assertFalse(OverlayCallerTransform.markWindow(gui));
        assertEquals(before, describe(setup));
        assertTrue(setup.tryCatchBlocks.isEmpty());
    }

    @Test
    public void forgeGuiSecondPassChangesNothing() throws Exception {
        ClassNode gui = read("net/minecraftforge/client/gui/overlay/ForgeGui");
        assertTrue(OverlayCallerTransform.markWindow(gui));
        MethodNode setup = method(gui, "setupOverlayRenderState", "(ZZ)V");
        List<String> once = describe(setup);
        assertFalse(OverlayCallerTransform.markWindow(gui));
        assertEquals(once, describe(setup));
    }

    @Test
    public void renderSystemMarksOnlyTheRenderThreadGet() throws Exception {
        ClassNode system = read(RS);
        MethodNode setShader = method(system, "setShader", "(Ljava/util/function/Supplier;)V");
        List<String> before = describe(setShader);
        MethodNode deferred = deferredLambda(system);
        List<String> deferredBefore = describe(deferred);

        assertEquals(1, OverlayCallerTransform.markInvocations(system));

        List<String> after = describe(setShader);
        int load = before.indexOf("INVOKEINTERFACE " + SUPPLIER + ".get()Ljava/lang/Object;") - 1;
        assertEquals("ALOAD 0", before.get(load));
        assertEquals(List.of("ALOAD 0", "ALOAD 0", "INVOKESTATIC " + C + ".pin(Ljava/util/function/Supplier;)V",
                        "INVOKEINTERFACE " + SUPPLIER + ".get()Ljava/lang/Object;", "INVOKESTATIC " + C + ".unpin()V",
                        "CHECKCAST net/minecraft/client/renderer/ShaderInstance",
                        "PUTSTATIC " + RS + ".shader:Lnet/minecraft/client/renderer/ShaderInstance;"),
                after.subList(load, load + 7));
        assertEquals(shifted(before.subList(0, load), load), after.subList(0, load));
        assertEquals(shifted(before.subList(load + 4, before.size()), load), after.subList(load + 7, after.size()));
        assertEquals(deferredBefore, describe(deferred));
        verifiesAndWrites(system, setShader);
    }

    @Test
    public void renderSystemMarksVeilsMergedHandler() throws Exception {
        ClassNode system = read(RS);
        MethodNode handler = mergeVeilHandler(system, true);
        assertTrue(OverlayCallerTransform.matchesVeilHandler(handler));

        assertEquals(2, OverlayCallerTransform.markInvocations(system));

        assertEquals(List.of("ALOAD 0", "ALOAD 0", "INVOKESTATIC " + C + ".pin(Ljava/util/function/Supplier;)V",
                "INVOKEINTERFACE " + SUPPLIER + ".get()Ljava/lang/Object;", "INVOKESTATIC " + C + ".unpin()V",
                "INSTANCEOF foundry/veil/impl/client/render/shader/ShaderProgramImpl$Wrapper", "IFNE ->8",
                "INVOKESTATIC foundry/veil/api/client/render/VeilRenderSystem.shaderUpdate()V", "RETURN"), describe(handler));
        verifiesAndWrites(system, handler);
        verifiesAndWrites(system, method(system, "setShader", "(Ljava/util/function/Supplier;)V"));
    }

    @Test
    public void renderSystemLeavesAnUncalledOrChangedHandlerAlone() throws Exception {
        ClassNode uncalled = read(RS);
        MethodNode stray = mergeVeilHandler(uncalled, false);
        List<String> strayBefore = describe(stray);
        assertEquals(1, OverlayCallerTransform.markInvocations(uncalled));
        assertEquals(strayBefore, describe(stray));

        ClassNode changed = read(RS);
        MethodNode handler = mergeVeilHandler(changed, true);
        handler.instructions.insert(new InsnNode(Opcodes.NOP));
        List<String> changedBefore = describe(handler);
        assertEquals(1, OverlayCallerTransform.markInvocations(changed));
        assertEquals(changedBefore, describe(handler));
    }

    @Test
    public void renderSystemSecondPassChangesNothing() throws Exception {
        ClassNode system = read(RS);
        mergeVeilHandler(system, true);
        assertEquals(2, OverlayCallerTransform.markInvocations(system));
        List<String> once = describe(method(system, "setShader", "(Ljava/util/function/Supplier;)V"));
        List<String> handlerOnce = describe(method(system, VEIL_HANDLER, null));
        assertEquals(0, OverlayCallerTransform.markInvocations(system));
        assertEquals(once, describe(method(system, "setShader", "(Ljava/util/function/Supplier;)V")));
        assertEquals(handlerOnce, describe(method(system, VEIL_HANDLER, null)));
    }

    @Test
    public void classUtilReturnsThePinnedTokenBeforeWalking() throws Exception {
        ClassNode util = read("com/buuz135/darkmodeeverywhere/ClassUtil");
        MethodNode lookup = method(util, "getCallerClassName", "()Ljava/lang/String;");
        List<String> before = describe(lookup);
        assertEquals(5, before.size());

        assertTrue(OverlayCallerTransform.shortcutLookup(util));

        List<String> expected = new ArrayList<>();
        expected.add("INVOKESTATIC " + C + ".take()Z");
        expected.add("IFEQ ->4");
        expected.add("LDC net.minecraftforge.client.gui.overlay.ForgeGui:setupOverlayRenderState");
        expected.add("ARETURN");
        expected.addAll(before);
        assertEquals(expected, describe(lookup));
        verifiesAndWrites(util, lookup);

        assertFalse(OverlayCallerTransform.shortcutLookup(util));
        assertEquals(expected, describe(lookup));
    }

    @Test
    public void classUtilWithAnotherWalkIsLeftUnchanged() throws Exception {
        ClassNode util = read("com/buuz135/darkmodeeverywhere/ClassUtil");
        MethodNode lookup = method(util, "getCallerClassName", "()Ljava/lang/String;");
        lookup.instructions.insert(new InsnNode(Opcodes.NOP));
        List<String> before = describe(lookup);
        assertFalse(OverlayCallerTransform.shortcutLookup(util));
        assertEquals(before, describe(lookup));
    }

    @Test
    public void callerMethodsMatchWhatTheMarksCall() throws Exception {
        ClassNode caller = read(C);
        assertPublicStatic(caller, "open", "(Ljava/util/function/Supplier;)Z");
        assertPublicStatic(caller, "close", "(Z)V");
        assertPublicStatic(caller, "pin", "(Ljava/util/function/Supplier;)V");
        assertPublicStatic(caller, "unpin", "()V");
        assertPublicStatic(caller, "take", "()Z");
        assertEquals("net.minecraftforge.client.gui.overlay.ForgeGui:setupOverlayRenderState", OverlayCaller.TOKEN);
    }

    /** Adds Veil's handler as Mixin merges it and, when {@code called}, its call at the end of setShader. */
    private static MethodNode mergeVeilHandler(ClassNode system, boolean called) {
        MethodNode handler = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC, VEIL_HANDLER,
                "(Ljava/util/function/Supplier;L" + CALLBACK + ";)V", null, null);
        LabelNode skip = new LabelNode();
        handler.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        handler.instructions.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, SUPPLIER, "get", "()Ljava/lang/Object;", true));
        handler.instructions.add(new TypeInsnNode(Opcodes.INSTANCEOF, "foundry/veil/impl/client/render/shader/ShaderProgramImpl$Wrapper"));
        handler.instructions.add(new JumpInsnNode(Opcodes.IFNE, skip));
        handler.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "foundry/veil/api/client/render/VeilRenderSystem", "shaderUpdate", "()V", false));
        handler.instructions.add(skip);
        handler.instructions.add(new InsnNode(Opcodes.RETURN));
        handler.maxLocals = 2;
        handler.maxStack = 1;
        system.methods.add(handler);
        if (called) {
            MethodNode setShader = method(system, "setShader", "(Ljava/util/function/Supplier;)V");
            List<AbstractInsnNode> code = code(setShader);
            AbstractInsnNode exit = code.get(code.size() - 1);
            assertEquals(Opcodes.RETURN, exit.getOpcode());
            InsnList tail = new InsnList();
            tail.add(new VarInsnNode(Opcodes.ALOAD, 0));
            tail.add(new InsnNode(Opcodes.ACONST_NULL));
            tail.add(new MethodInsnNode(Opcodes.INVOKESTATIC, RS, VEIL_HANDLER, handler.desc, false));
            setShader.instructions.insertBefore(exit, tail);
            setShader.maxStack = Math.max(setShader.maxStack, 2);
        }
        return handler;
    }

    /** Jumps that land past the marked load move by the three inserted instructions. */
    private static List<String> shifted(List<String> lines, int load) {
        List<String> moved = new ArrayList<>();
        for (String line : lines) {
            int arrow = line.indexOf(" ->");
            if (arrow < 0 || Integer.parseInt(line.substring(arrow + 3)) <= load) {
                moved.add(line);
            } else {
                moved.add(line.substring(0, arrow + 3) + (Integer.parseInt(line.substring(arrow + 3)) + 3));
            }
        }
        return moved;
    }

    private static MethodNode deferredLambda(ClassNode system) {
        for (MethodNode method : system.methods) {
            if (!method.name.startsWith("lambda$setShader$") || !method.desc.equals("(Ljava/util/function/Supplier;)V")) continue;
            for (AbstractInsnNode node : method.instructions) {
                if (node instanceof FieldInsnNode field && field.name.equals("shader")) return method;
            }
        }
        throw new AssertionError("setShader's deferred lambda was not found");
    }

    private static void assertPublicStatic(ClassNode owner, String name, String desc) {
        MethodNode method = method(owner, name, desc);
        assertEquals(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, method.access & (Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC));
    }

    private static void verifiesAndWrites(ClassNode owner, MethodNode method) throws Exception {
        new Analyzer<BasicValue>(new BasicVerifier()).analyze(owner.name, method);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override
            protected String getCommonSuperClass(String first, String second) {
                return "java/lang/Object";
            }
        };
        owner.accept(writer);
        ClassNode reread = new ClassNode();
        new ClassReader(writer.toByteArray()).accept(reread, 0);
        assertEquals(describe(method), describe(method(reread, method.name, method.desc)));
    }

    private static ClassNode read(String name) throws IOException {
        try (InputStream in = OverlayCallerTransformTest.class.getClassLoader().getResourceAsStream(name + ".class")) {
            assertNotNull(name, in);
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        }
    }

    private static MethodNode method(ClassNode owner, String name, String desc) {
        return owner.methods.stream()
                .filter(method -> method.name.equals(name) && (desc == null || method.desc.equals(desc)))
                .findFirst().orElseThrow(() -> new AssertionError(owner.name + "." + name + desc));
    }

    private static AbstractInsnNode landing(LabelNode label) {
        AbstractInsnNode landing = label;
        while (landing.getOpcode() < 0) landing = landing.getNext();
        return landing;
    }

    private static List<AbstractInsnNode> code(MethodNode method) {
        return OverlayCallerTransform.code(method);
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
            } else if (node instanceof InvokeDynamicInsnNode indy) {
                lines.add(op + " " + indy.name + indy.desc + " " + indy.bsmArgs[1]);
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
