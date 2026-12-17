package art.arcane.auram.compat.citadel;

import com.mojang.logging.LogUtils;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Citadel 2.6.2 injects {@code citadel_getFluidRenderLayer} at the tail of
 * {@code ItemBlockRenderTypes.getRenderLayer(FluidState)}. It builds an {@code EventGetFluidRenderType}, posts it
 * and applies its render type on {@code ALLOW}. Once that handler is merged, this puts
 * {@code if (FluidLayerEvents.unobserved()) return;} in front of it. The original body is left as it was, so
 * whenever a listener exists the event is built, posted and read exactly as before.
 * <p>
 * The new branch has no stack map frame; Mixin reports the class as transformed, so ModLauncher recomputes them.
 */
public final class FluidLayerEventSkip {
    static final String EVENT = "com/github/alexthe666/citadel/client/event/EventGetFluidRenderType";
    private static final String FLUID_STATE = "Lnet/minecraft/world/level/material/FluidState;";
    private static final String RENDER_TYPE = "net/minecraft/client/renderer/RenderType";
    private static final String CALLBACK = "org/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable";
    private static final String HANDLER_DESC = "(" + FLUID_STATE + "L" + CALLBACK + ";)V";
    private static final String RESULT = "net/minecraftforge/eventbus/api/Event$Result";
    private static final String GATE = "art/arcane/auram/compat/citadel/FluidLayerEvents";

    private FluidLayerEventSkip() {}

    /** Guards every merged Citadel handler of the installed shape. Anything else is left unmodified. */
    public static int apply(ClassNode target) {
        int guarded = 0;
        boolean unfamiliar = false;
        for (MethodNode method : target.methods) {
            if (!buildsEvent(method)) continue;
            if (!matchesHandler(method)) {
                unfamiliar = true;
                continue;
            }
            LabelNode body = new LabelNode();
            InsnList guard = new InsnList();
            guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GATE, "unobserved", "()Z", false));
            guard.add(new JumpInsnNode(Opcodes.IFEQ, body));
            guard.add(new InsnNode(Opcodes.RETURN));
            guard.add(body);
            method.instructions.insert(guard);
            method.maxStack = Math.max(method.maxStack, 1);
            guarded++;
        }
        if (unfamiliar) {
            LogUtils.getLogger().warn("Citadel's fluid layer handler has an unfamiliar shape; leaving it unchanged");
        } else if (guarded == 0) {
            LogUtils.getLogger().warn("Citadel's fluid layer handler was not found in {}; leaving it unchanged", target.name);
        }
        return guarded;
    }

    private static boolean buildsEvent(MethodNode method) {
        for (AbstractInsnNode node : method.instructions) {
            if (node.getOpcode() == Opcodes.NEW && ((TypeInsnNode) node).desc.equals(EVENT)) return true;
        }
        return false;
    }

    /** The full installed body, ignoring labels, line numbers and frames. */
    private static boolean matchesHandler(MethodNode method) {
        if ((method.access & Opcodes.ACC_STATIC) == 0 || !method.desc.equals(HANDLER_DESC)) return false;
        if (method.tryCatchBlocks != null && !method.tryCatchBlocks.isEmpty()) return false;
        List<AbstractInsnNode> code = new ArrayList<>();
        for (AbstractInsnNode node : method.instructions) {
            if (node.getOpcode() >= 0) code.add(node);
        }
        if (code.size() != 21) return false;
        int i = 0;
        return type(code.get(i++), Opcodes.NEW, EVENT)
                && code.get(i++).getOpcode() == Opcodes.DUP
                && local(code.get(i++), Opcodes.ALOAD, 0)
                && local(code.get(i++), Opcodes.ALOAD, 1)
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, CALLBACK, "getReturnValue", "()Ljava/lang/Object;")
                && type(code.get(i++), Opcodes.CHECKCAST, RENDER_TYPE)
                && call(code.get(i++), Opcodes.INVOKESPECIAL, EVENT, "<init>", "(" + FLUID_STATE + "L" + RENDER_TYPE + ";)V")
                && local(code.get(i++), Opcodes.ASTORE, 2)
                && field(code.get(i++), "net/minecraftforge/common/MinecraftForge", "EVENT_BUS", "Lnet/minecraftforge/eventbus/api/IEventBus;")
                && local(code.get(i++), Opcodes.ALOAD, 2)
                && call(code.get(i++), Opcodes.INVOKEINTERFACE, "net/minecraftforge/eventbus/api/IEventBus", "post", "(Lnet/minecraftforge/eventbus/api/Event;)Z")
                && code.get(i++).getOpcode() == Opcodes.POP
                && local(code.get(i++), Opcodes.ALOAD, 2)
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, EVENT, "getResult", "()L" + RESULT + ";")
                && field(code.get(i++), RESULT, "ALLOW", "L" + RESULT + ";")
                && code.get(i++).getOpcode() == Opcodes.IF_ACMPNE
                && local(code.get(i++), Opcodes.ALOAD, 1)
                && local(code.get(i++), Opcodes.ALOAD, 2)
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, EVENT, "getRenderType", "()L" + RENDER_TYPE + ";")
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, CALLBACK, "setReturnValue", "(Ljava/lang/Object;)V")
                && code.get(i).getOpcode() == Opcodes.RETURN;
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

    private static boolean field(AbstractInsnNode node, String owner, String name, String desc) {
        if (node.getOpcode() != Opcodes.GETSTATIC) return false;
        FieldInsnNode field = (FieldInsnNode) node;
        return field.owner.equals(owner) && field.name.equals(name) && field.desc.equals(desc);
    }
}
