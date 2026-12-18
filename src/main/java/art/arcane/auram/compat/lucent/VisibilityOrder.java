package art.arcane.auram.compat.lucent;

import com.mojang.logging.LogUtils;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Lucent 1.5.5 filters each entity's light sources in {@code getEntityLightLevel} with
 * {@code removeIf(e -> !visible)}. With through-walls lighting off, the lambda resolves the source once, traces an
 * eye ray to it, and then keeps it anyway when the player is within 24 blocks of the entity or the source has sky
 * light above 8. This replaces the ray, distance and sky block with {@link LucentVisibility#visible}, which runs the
 * same three checks with the ray last. The config read, the through-walls guard, the single
 * {@code VecTransformer.applyForEntity} call and the {@code return !visible} are left as they were.
 * <p>
 * Removed branches leave no stack map frames behind; Mixin reports the class as transformed, so ModLauncher
 * recomputes them.
 */
public final class VisibilityOrder {
    static final String ENGINE = "com/legacy/lucent/core/dynamic_lighting/DynamicLightingEngine";
    static final String LAMBDA_DESC = "(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/player/Player;Ljava/util/Map$Entry;)Z";
    static final String HELPER = "art/arcane/auram/compat/lucent/LucentVisibility";
    static final String HELPER_DESC = "(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;"
            + "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/Vec3;)Z";
    private static final String CLIP_CONTEXT = "net/minecraft/world/level/ClipContext";
    private static final String LEVEL = "net/minecraft/world/level/Level";
    private static final String VEC3 = "net/minecraft/world/phys/Vec3";
    private static final String LEVEL_DESC = "()L" + LEVEL + ";";
    private static final String VEC3_DESC = "()L" + VEC3 + ";";
    private static final String TRANSFORMER = "com/legacy/lucent/api/VecTransformer";
    /** Real instructions before the replaced block: config read, guard, source resolution. */
    static final int BLOCK_START = 14;
    /** The {@code visible = true} store that ends the replaced block. */
    static final int BLOCK_END = 54;
    private static final int LENGTH = 61;

    private VisibilityOrder() {}

    /** Rewrites every visibility lambda of the installed shape. Anything else is left unmodified. */
    public static int apply(ClassNode target) {
        int rewritten = 0;
        boolean unfamiliar = false;
        for (MethodNode method : target.methods) {
            if (!method.desc.equals(LAMBDA_DESC) || !tracesRay(method)) continue;
            List<AbstractInsnNode> code = code(method);
            if (!matches(method, code)) {
                unfamiliar = true;
                continue;
            }
            rewrite(method, code);
            rewritten++;
        }
        if (unfamiliar) {
            LogUtils.getLogger().warn("Lucent's light source visibility test has an unfamiliar shape; leaving it unchanged");
        } else if (rewritten == 0) {
            LogUtils.getLogger().warn("Lucent's light source visibility test was not found in {}; leaving it unchanged", target.name);
        }
        return rewritten;
    }

    private static void rewrite(MethodNode method, List<AbstractInsnNode> code) {
        InsnList visible = new InsnList();
        visible.add(new MethodInsnNode(Opcodes.INVOKESTATIC, ENGINE, "level", LEVEL_DESC, false));
        visible.add(new MethodInsnNode(Opcodes.INVOKESTATIC, ENGINE, "playerPos", VEC3_DESC, false));
        visible.add(new VarInsnNode(Opcodes.ALOAD, 0));
        visible.add(new VarInsnNode(Opcodes.ALOAD, 1));
        visible.add(new VarInsnNode(Opcodes.ALOAD, 4));
        visible.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "visible", HELPER_DESC, false));
        visible.add(new VarInsnNode(Opcodes.ISTORE, 3));
        AbstractInsnNode end = code.get(BLOCK_END);
        method.instructions.insertBefore(code.get(BLOCK_START), visible);
        // Labels stay: the local variable and line number tables still point at them.
        for (AbstractInsnNode node = code.get(BLOCK_START), next; ; node = next) {
            next = node.getNext();
            if (node.getOpcode() >= 0 || node instanceof FrameNode) method.instructions.remove(node);
            if (node == end) break;
        }
        method.maxStack = Math.max(method.maxStack, 5);
    }

    private static boolean tracesRay(MethodNode method) {
        for (AbstractInsnNode node : method.instructions) {
            if (node.getOpcode() == Opcodes.NEW && ((TypeInsnNode) node).desc.equals(CLIP_CONTEXT)) return true;
        }
        return false;
    }

    private static List<AbstractInsnNode> code(MethodNode method) {
        List<AbstractInsnNode> code = new ArrayList<>();
        for (AbstractInsnNode node : method.instructions) {
            if (node.getOpcode() >= 0) code.add(node);
        }
        return code;
    }

    /** The full installed body, including where every branch lands. Labels, line numbers and frames are ignored. */
    static boolean matches(MethodNode method, List<AbstractInsnNode> code) {
        if ((method.access & Opcodes.ACC_STATIC) == 0) return false;
        if (method.tryCatchBlocks != null && !method.tryCatchBlocks.isEmpty()) return false;
        if (code.size() != LENGTH) return false;
        int i = 0;
        return field(code.get(i++), Opcodes.GETSTATIC, "com/legacy/lucent/core/LucentConfig", "CLIENT", "Lcom/legacy/lucent/core/LucentConfig$ClientConfig;")
                && field(code.get(i++), Opcodes.GETFIELD, "com/legacy/lucent/core/LucentConfig$ClientConfig", "seeThroughWalls", "Lnet/minecraftforge/common/ForgeConfigSpec$BooleanValue;")
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, "net/minecraftforge/common/ForgeConfigSpec$BooleanValue", "get", "()Ljava/lang/Object;")
                && type(code.get(i++), Opcodes.CHECKCAST, "java/lang/Boolean")
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, "java/lang/Boolean", "booleanValue", "()Z")
                && local(code.get(i++), Opcodes.ISTORE, 3)
                && local(code.get(i++), Opcodes.ILOAD, 3)
                && jump(code, i++, Opcodes.IFNE, 55)
                && local(code.get(i++), Opcodes.ALOAD, 2)
                && call(code.get(i++), Opcodes.INVOKEINTERFACE, "java/util/Map$Entry", "getKey", "()Ljava/lang/Object;")
                && type(code.get(i++), Opcodes.CHECKCAST, TRANSFORMER)
                && local(code.get(i++), Opcodes.ALOAD, 0)
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, TRANSFORMER, "applyForEntity", "(Lnet/minecraft/world/entity/Entity;)L" + VEC3 + ";")
                && local(code.get(i++), Opcodes.ASTORE, 4)
                // visible = level().clip(new ClipContext(playerPos().add(0, player.getEyeHeight(), 0), pos, VISUAL, NONE, entity)).getType() == MISS
                && call(code.get(i++), Opcodes.INVOKESTATIC, ENGINE, "level", LEVEL_DESC)
                && type(code.get(i++), Opcodes.NEW, CLIP_CONTEXT)
                && code.get(i++).getOpcode() == Opcodes.DUP
                && call(code.get(i++), Opcodes.INVOKESTATIC, ENGINE, "playerPos", VEC3_DESC)
                && code.get(i++).getOpcode() == Opcodes.DCONST_0
                && local(code.get(i++), Opcodes.ALOAD, 1)
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, "net/minecraft/world/entity/player/Player", "m_20192_", "()F")
                && code.get(i++).getOpcode() == Opcodes.F2D
                && code.get(i++).getOpcode() == Opcodes.DCONST_0
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, VEC3, "m_82520_", "(DDD)L" + VEC3 + ";")
                && local(code.get(i++), Opcodes.ALOAD, 4)
                && field(code.get(i++), Opcodes.GETSTATIC, CLIP_CONTEXT + "$Block", "VISUAL", "L" + CLIP_CONTEXT + "$Block;")
                && field(code.get(i++), Opcodes.GETSTATIC, CLIP_CONTEXT + "$Fluid", "NONE", "L" + CLIP_CONTEXT + "$Fluid;")
                && local(code.get(i++), Opcodes.ALOAD, 0)
                && call(code.get(i++), Opcodes.INVOKESPECIAL, CLIP_CONTEXT, "<init>", "(L" + VEC3 + ";L" + VEC3 + ";L" + CLIP_CONTEXT
                        + "$Block;L" + CLIP_CONTEXT + "$Fluid;Lnet/minecraft/world/entity/Entity;)V")
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, LEVEL, "m_45547_", "(L" + CLIP_CONTEXT + ";)Lnet/minecraft/world/phys/BlockHitResult;")
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, "net/minecraft/world/phys/BlockHitResult", "m_6662_", "()Lnet/minecraft/world/phys/HitResult$Type;")
                && field(code.get(i++), Opcodes.GETSTATIC, "net/minecraft/world/phys/HitResult$Type", "MISS", "Lnet/minecraft/world/phys/HitResult$Type;")
                && jump(code, i++, Opcodes.IF_ACMPNE, 35)
                && code.get(i++).getOpcode() == Opcodes.ICONST_1
                && jump(code, i++, Opcodes.GOTO, 36)
                && code.get(i++).getOpcode() == Opcodes.ICONST_0
                && local(code.get(i++), Opcodes.ISTORE, 3)
                // if (!visible && playerPos().distanceTo(entity.position()) < 24 || level().getBrightness(SKY, containing(pos)) > 8) visible = true
                && local(code.get(i++), Opcodes.ILOAD, 3)
                && jump(code, i++, Opcodes.IFNE, 46)
                && call(code.get(i++), Opcodes.INVOKESTATIC, ENGINE, "playerPos", VEC3_DESC)
                && local(code.get(i++), Opcodes.ALOAD, 0)
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, "net/minecraft/world/entity/Entity", "m_20182_", "()L" + VEC3 + ";")
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, VEC3, "m_82554_", "(L" + VEC3 + ";)D")
                && constant(code.get(i++), 24.0D)
                && code.get(i++).getOpcode() == Opcodes.DCMPG
                && jump(code, i++, Opcodes.IFLT, 53)
                && call(code.get(i++), Opcodes.INVOKESTATIC, ENGINE, "level", LEVEL_DESC)
                && field(code.get(i++), Opcodes.GETSTATIC, "net/minecraft/world/level/LightLayer", "SKY", "Lnet/minecraft/world/level/LightLayer;")
                && local(code.get(i++), Opcodes.ALOAD, 4)
                && call(code.get(i++), Opcodes.INVOKESTATIC, "net/minecraft/core/BlockPos", "m_274446_", "(Lnet/minecraft/core/Position;)Lnet/minecraft/core/BlockPos;")
                && call(code.get(i++), Opcodes.INVOKEVIRTUAL, LEVEL, "m_45517_", "(Lnet/minecraft/world/level/LightLayer;Lnet/minecraft/core/BlockPos;)I")
                && push(code.get(i++), 8)
                && jump(code, i++, Opcodes.IF_ICMPLE, 55)
                && code.get(i++).getOpcode() == Opcodes.ICONST_1
                && local(code.get(i++), Opcodes.ISTORE, 3)
                // return !visible
                && local(code.get(i++), Opcodes.ILOAD, 3)
                && jump(code, i++, Opcodes.IFNE, 59)
                && code.get(i++).getOpcode() == Opcodes.ICONST_1
                && jump(code, i++, Opcodes.GOTO, 60)
                && code.get(i++).getOpcode() == Opcodes.ICONST_0
                && code.get(i).getOpcode() == Opcodes.IRETURN;
    }

    private static boolean jump(List<AbstractInsnNode> code, int index, int opcode, int target) {
        AbstractInsnNode node = code.get(index);
        if (node.getOpcode() != opcode) return false;
        AbstractInsnNode landing = ((JumpInsnNode) node).label;
        while (landing != null && landing.getOpcode() < 0) landing = landing.getNext();
        return landing == code.get(target);
    }

    private static boolean type(AbstractInsnNode node, int opcode, String desc) {
        return node.getOpcode() == opcode && ((TypeInsnNode) node).desc.equals(desc);
    }

    private static boolean local(AbstractInsnNode node, int opcode, int index) {
        return node.getOpcode() == opcode && ((VarInsnNode) node).var == index;
    }

    private static boolean constant(AbstractInsnNode node, double value) {
        return node.getOpcode() == Opcodes.LDC && ((LdcInsnNode) node).cst instanceof Double number && number == value;
    }

    private static boolean push(AbstractInsnNode node, int value) {
        return node.getOpcode() == Opcodes.BIPUSH && ((IntInsnNode) node).operand == value;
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
