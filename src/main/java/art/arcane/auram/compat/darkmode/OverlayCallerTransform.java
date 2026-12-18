package art.arcane.auram.compat.darkmode;

import com.mojang.logging.LogUtils;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Adds the {@link OverlayCaller} marks to the installed classes. Each method is matched against its installed shape
 * first and left unchanged, with a warning, when it differs:
 * <ul>
 * <li>{@link #markWindow}: Forge 47.4.10's {@code ForgeGui.setupOverlayRenderState} passes its supplier to
 * {@code OverlayCaller.open} before {@code RenderSystem.setShader} and calls {@code close} after it, also when it
 * throws.</li>
 * <li>{@link #markInvocations}: in {@code RenderSystem.setShader}, the render thread branch's {@code supplier.get()},
 * and the same call in Veil 1.0.0.296's merged TAIL handler, are put between {@code pin} and {@code unpin}. The deferred
 * branch is left alone.</li>
 * <li>{@link #shortcutLookup}: Dark Mode Everywhere 1.2.5's {@code ClassUtil.getCallerClassName} returns
 * {@link OverlayCaller#TOKEN} when {@code take} is true and walks as before otherwise.</li>
 * </ul>
 * New branches and handlers have no stack map frames; Mixin reports the classes as transformed, so ModLauncher
 * recomputes them.
 */
public final class OverlayCallerTransform {
    static final String CALLER = "art/arcane/auram/compat/darkmode/OverlayCaller";
    private static final String RENDER_SYSTEM = "com/mojang/blaze3d/systems/RenderSystem";
    private static final String SUPPLIER = "java/util/function/Supplier";
    private static final String TAKES_SUPPLIER = "(L" + SUPPLIER + ";)V";
    private static final String GET_DESC = "()Ljava/lang/Object;";
    private static final String SHADER = "net/minecraft/client/renderer/ShaderInstance";
    private static final String GAME_RENDERER = "net/minecraft/client/renderer/GameRenderer";
    /** {@code GameRenderer.getPositionTexShader} under its production and development names. */
    private static final Set<String> TEX_SHADER = Set.of("m_172817_", "getPositionTexShader");
    private static final String VEIL_HANDLER_DESC = "(L" + SUPPLIER + ";Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V";
    private static final String VEIL_WRAPPER = "foundry/veil/impl/client/render/shader/ShaderProgramImpl$Wrapper";
    private static final String VEIL_SYSTEM = "foundry/veil/api/client/render/VeilRenderSystem";
    private static final String CLASS_UTIL = "com/buuz135/darkmodeeverywhere/ClassUtil";
    private static final String METAFACTORY = "java/lang/invoke/LambdaMetafactory";

    private OverlayCallerTransform() {}

    /** ForgeGui. Returns true if the window marks were added. */
    public static boolean markWindow(ClassNode target) {
        MethodNode method = find(target, "setupOverlayRenderState", "(ZZ)V");
        if (method == null) {
            LogUtils.getLogger().warn("ForgeGui.setupOverlayRenderState was not found in {}; leaving it unchanged", target.name);
            return false;
        }
        List<AbstractInsnNode> code = code(method);
        if (!matchesOverlaySetup(method, code)) {
            LogUtils.getLogger().warn("ForgeGui.setupOverlayRenderState has an unfamiliar shape; leaving it unchanged");
            return false;
        }
        AbstractInsnNode bind = code.get(17);
        int opened = method.maxLocals;
        LabelNode start = new LabelNode();
        LabelNode end = new LabelNode();
        LabelNode handler = new LabelNode();

        InsnList before = new InsnList();
        before.add(new InsnNode(Opcodes.DUP));
        before.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CALLER, "open", "(L" + SUPPLIER + ";)Z", false));
        before.add(new VarInsnNode(Opcodes.ISTORE, opened));
        before.add(start);
        method.instructions.insertBefore(bind, before);

        InsnList after = new InsnList();
        after.add(end);
        after.add(new VarInsnNode(Opcodes.ILOAD, opened));
        after.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CALLER, "close", "(Z)V", false));
        method.instructions.insert(bind, after);

        InsnList rethrow = new InsnList();
        rethrow.add(handler);
        rethrow.add(new VarInsnNode(Opcodes.ILOAD, opened));
        rethrow.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CALLER, "close", "(Z)V", false));
        rethrow.add(new InsnNode(Opcodes.ATHROW));
        method.instructions.add(rethrow);

        method.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, null));
        method.maxLocals = opened + 1;
        method.maxStack = Math.max(method.maxStack, 2);
        return true;
    }

    /** RenderSystem. Returns how many {@code supplier.get()} calls were marked: 0, 1 without Veil, 2 with it. */
    public static int markInvocations(ClassNode target) {
        MethodNode setShader = find(target, "setShader", TAKES_SUPPLIER);
        if (setShader == null || (setShader.access & Opcodes.ACC_STATIC) == 0) {
            LogUtils.getLogger().warn("RenderSystem.setShader was not found in {}; leaving it unchanged", target.name);
            return 0;
        }
        List<AbstractInsnNode> code = code(setShader);
        int direct = synchronousGet(code);
        if (direct < 0) {
            LogUtils.getLogger().warn("RenderSystem.setShader has an unfamiliar shape; leaving it unchanged");
            return 0;
        }
        mark(setShader, code.get(direct), code.get(direct + 1));
        int marked = 1;
        for (MethodNode method : target.methods) {
            if (method == setShader || !calls(code, target.name, method) || !matchesVeilHandler(method)) continue;
            List<AbstractInsnNode> body = code(method);
            mark(method, body.get(0), body.get(1));
            marked++;
        }
        return marked;
    }

    /** ClassUtil. Returns true if the shortcut was added. */
    public static boolean shortcutLookup(ClassNode target) {
        MethodNode method = find(target, "getCallerClassName", "()Ljava/lang/String;");
        if (method == null) {
            LogUtils.getLogger().warn("Dark Mode Everywhere's ClassUtil.getCallerClassName was not found in {}; leaving it unchanged", target.name);
            return false;
        }
        if (!matchesLookup(method, code(method))) {
            LogUtils.getLogger().warn("Dark Mode Everywhere's ClassUtil.getCallerClassName has an unfamiliar shape; leaving it unchanged");
            return false;
        }
        LabelNode walk = new LabelNode();
        InsnList shortcut = new InsnList();
        shortcut.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CALLER, "take", "()Z", false));
        shortcut.add(new JumpInsnNode(Opcodes.IFEQ, walk));
        shortcut.add(new LdcInsnNode(OverlayCaller.TOKEN));
        shortcut.add(new InsnNode(Opcodes.ARETURN));
        shortcut.add(walk);
        method.instructions.insert(shortcut);
        method.maxStack = Math.max(method.maxStack, 1);
        return true;
    }

    private static void mark(MethodNode method, AbstractInsnNode load, AbstractInsnNode get) {
        InsnList pin = new InsnList();
        pin.add(new VarInsnNode(Opcodes.ALOAD, 0));
        pin.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CALLER, "pin", TAKES_SUPPLIER, false));
        method.instructions.insert(load, pin);
        method.instructions.insert(get, new MethodInsnNode(Opcodes.INVOKESTATIC, CALLER, "unpin", "()V", false));
        method.maxStack = Math.max(method.maxStack, 2);
    }

    /**
     * The render thread branch: {@code if (isOnRenderThread()) shader = supplier.get()}. It must hold the only
     * {@code Supplier.get} call in setShader and be where {@code isOnRenderThread}'s IFNE lands.
     */
    private static int synchronousGet(List<AbstractInsnNode> code) {
        int found = -1;
        int gets = 0;
        for (int i = 0; i < code.size(); i++) {
            if (call(code.get(i), Opcodes.INVOKEINTERFACE, SUPPLIER, "get", GET_DESC)) gets++;
            if (i + 1 >= code.size() || !call(code.get(i), Opcodes.INVOKESTATIC, RENDER_SYSTEM, "isOnRenderThread", "()Z")) continue;
            if (code.get(i + 1).getOpcode() != Opcodes.IFNE) continue;
            int landing = code.indexOf(landing((JumpInsnNode) code.get(i + 1)));
            if (landing < 0 || landing + 3 >= code.size()) continue;
            if (local(code.get(landing), Opcodes.ALOAD, 0)
                    && call(code.get(landing + 1), Opcodes.INVOKEINTERFACE, SUPPLIER, "get", GET_DESC)
                    && type(code.get(landing + 2), Opcodes.CHECKCAST, SHADER)
                    && field(code.get(landing + 3), Opcodes.PUTSTATIC, RENDER_SYSTEM, "shader", "L" + SHADER + ";")) {
                if (found >= 0) return -1;
                found = landing;
            }
        }
        return gets == 1 ? found : -1;
    }

    private static boolean calls(List<AbstractInsnNode> code, String owner, MethodNode method) {
        for (AbstractInsnNode node : code) {
            if (call(node, Opcodes.INVOKESTATIC, owner, method.name, method.desc)) return true;
        }
        return false;
    }

    /** {@code if (!(shader.get() instanceof ShaderProgramImpl.Wrapper)) VeilRenderSystem.shaderUpdate();} */
    static boolean matchesVeilHandler(MethodNode method) {
        if ((method.access & Opcodes.ACC_STATIC) == 0 || !method.desc.equals(VEIL_HANDLER_DESC)) return false;
        if (method.tryCatchBlocks != null && !method.tryCatchBlocks.isEmpty()) return false;
        List<AbstractInsnNode> code = code(method);
        if (code.size() != 6) return false;
        return local(code.get(0), Opcodes.ALOAD, 0)
                && call(code.get(1), Opcodes.INVOKEINTERFACE, SUPPLIER, "get", GET_DESC)
                && type(code.get(2), Opcodes.INSTANCEOF, VEIL_WRAPPER)
                && jump(code, 3, Opcodes.IFNE, 5)
                && call(code.get(4), Opcodes.INVOKESTATIC, VEIL_SYSTEM, "shaderUpdate", "()V")
                && code.get(5).getOpcode() == Opcodes.RETURN;
    }

    /** The full installed body, including where every branch lands. Labels, line numbers and frames are ignored. */
    static boolean matchesOverlaySetup(MethodNode method, List<AbstractInsnNode> code) {
        if ((method.access & Opcodes.ACC_STATIC) != 0) return false;
        if (method.tryCatchBlocks != null && !method.tryCatchBlocks.isEmpty()) return false;
        if (code.size() != 19) return false;
        return local(code.get(0), Opcodes.ILOAD, 1)
                && jump(code, 1, Opcodes.IFEQ, 5)
                && call(code.get(2), Opcodes.INVOKESTATIC, RENDER_SYSTEM, "enableBlend", "()V")
                && call(code.get(3), Opcodes.INVOKESTATIC, RENDER_SYSTEM, "defaultBlendFunc", "()V")
                && jump(code, 4, Opcodes.GOTO, 6)
                && call(code.get(5), Opcodes.INVOKESTATIC, RENDER_SYSTEM, "disableBlend", "()V")
                && local(code.get(6), Opcodes.ILOAD, 2)
                && jump(code, 7, Opcodes.IFEQ, 10)
                && call(code.get(8), Opcodes.INVOKESTATIC, RENDER_SYSTEM, "enableDepthTest", "()V")
                && jump(code, 9, Opcodes.GOTO, 11)
                && call(code.get(10), Opcodes.INVOKESTATIC, RENDER_SYSTEM, "disableDepthTest", "()V")
                && code.get(11).getOpcode() == Opcodes.FCONST_1
                && code.get(12).getOpcode() == Opcodes.FCONST_1
                && code.get(13).getOpcode() == Opcodes.FCONST_1
                && code.get(14).getOpcode() == Opcodes.FCONST_1
                && call(code.get(15), Opcodes.INVOKESTATIC, RENDER_SYSTEM, "setShaderColor", "(FFFF)V")
                && lambda(code.get(16), "get", "()L" + SUPPLIER + ";", GAME_RENDERER, TEX_SHADER, "()L" + SHADER + ";")
                && call(code.get(17), Opcodes.INVOKESTATIC, RENDER_SYSTEM, "setShader", TAKES_SUPPLIER)
                && code.get(18).getOpcode() == Opcodes.RETURN;
    }

    /** {@code return StackWalker.getInstance().walk(ClassUtil::walkForCallerClassName);} */
    static boolean matchesLookup(MethodNode method, List<AbstractInsnNode> code) {
        if ((method.access & Opcodes.ACC_STATIC) == 0) return false;
        if (method.tryCatchBlocks != null && !method.tryCatchBlocks.isEmpty()) return false;
        if (code.size() != 5) return false;
        return call(code.get(0), Opcodes.INVOKESTATIC, "java/lang/StackWalker", "getInstance", "()Ljava/lang/StackWalker;")
                && lambda(code.get(1), "apply", "()Ljava/util/function/Function;", CLASS_UTIL, Set.of("walkForCallerClassName"),
                        "(Ljava/util/stream/Stream;)Ljava/lang/String;")
                && call(code.get(2), Opcodes.INVOKEVIRTUAL, "java/lang/StackWalker", "walk", "(Ljava/util/function/Function;)Ljava/lang/Object;")
                && type(code.get(3), Opcodes.CHECKCAST, "java/lang/String")
                && code.get(4).getOpcode() == Opcodes.ARETURN;
    }

    private static MethodNode find(ClassNode target, String name, String desc) {
        for (MethodNode method : target.methods) {
            if (method.name.equals(name) && method.desc.equals(desc)) return method;
        }
        return null;
    }

    static List<AbstractInsnNode> code(MethodNode method) {
        List<AbstractInsnNode> code = new ArrayList<>();
        for (AbstractInsnNode node : method.instructions) {
            if (node.getOpcode() >= 0) code.add(node);
        }
        return code;
    }

    private static AbstractInsnNode landing(JumpInsnNode jump) {
        AbstractInsnNode landing = jump.label;
        while (landing != null && landing.getOpcode() < 0) landing = landing.getNext();
        return landing;
    }

    private static boolean jump(List<AbstractInsnNode> code, int index, int opcode, int target) {
        AbstractInsnNode node = code.get(index);
        return node.getOpcode() == opcode && landing((JumpInsnNode) node) == code.get(target);
    }

    /** A LambdaMetafactory call site whose implementation is the given static method. */
    private static boolean lambda(AbstractInsnNode node, String name, String desc, String owner, Set<String> names, String implDesc) {
        if (node.getOpcode() != Opcodes.INVOKEDYNAMIC) return false;
        InvokeDynamicInsnNode indy = (InvokeDynamicInsnNode) node;
        if (!indy.name.equals(name) || !indy.desc.equals(desc)) return false;
        if (!indy.bsm.getOwner().equals(METAFACTORY) || !indy.bsm.getName().equals("metafactory")) return false;
        if (indy.bsmArgs.length != 3 || !(indy.bsmArgs[1] instanceof Handle impl)) return false;
        return impl.getTag() == Opcodes.H_INVOKESTATIC && impl.getOwner().equals(owner)
                && names.contains(impl.getName()) && impl.getDesc().equals(implDesc);
    }

    private static boolean type(AbstractInsnNode node, int opcode, String desc) {
        return node.getOpcode() == opcode && ((TypeInsnNode) node).desc.equals(desc);
    }

    private static boolean local(AbstractInsnNode node, int opcode, int index) {
        return node.getOpcode() == opcode && ((VarInsnNode) node).var == index;
    }

    private static boolean call(AbstractInsnNode node, int opcode, String owner, String name, String desc) {
        if (node.getOpcode() != opcode) return false;
        MethodInsnNode call = (MethodInsnNode) node;
        return call.owner.equals(owner) && call.name.equals(name) && call.desc.equals(desc);
    }

    private static boolean field(AbstractInsnNode node, int opcode, String owner, String name, String desc) {
        if (node.getOpcode() != opcode) return false;
        FieldInsnNode field = (FieldInsnNode) node;
        return field.owner.equals(owner) && field.name.equals(name) && field.desc.equals(desc);
    }
}
