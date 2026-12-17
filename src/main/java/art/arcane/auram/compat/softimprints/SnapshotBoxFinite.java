package art.arcane.auram.compat.softimprints;

import com.mojang.logging.LogUtils;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.ClassNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Soft Imprints' {@code ModelContactSnapshotBox.fromQuad} packs its twelve coordinates into a new
 * {@code double[12]} only to pass them to {@code allFinite(double...)}. In game the array survives escape
 * analysis on the EMF capture path. This rewrites that call site to pass the twelve doubles directly.
 */
public final class SnapshotBoxFinite {
    static final String TARGET = "com/nine/softimprints/core/contact/model/snapshot/ModelContactSnapshotBox";
    private static final String FROM_QUAD_DESC = "(DDDDDDDDDDDD)L" + TARGET + ";";
    private static final String SCALAR_DESC = "(DDDDDDDDDDDD)Z";
    private static final int COORDINATES = 12;

    private SnapshotBoxFinite() {}

    /** The same ordered, short-circuit test as {@code allFinite(double...)} over the same twelve values. */
    public static boolean allFinite(double x0, double y0, double z0, double x1, double y1, double z1,
                                    double x2, double y2, double z2, double x3, double y3, double z3) {
        return Double.isFinite(x0) && Double.isFinite(y0) && Double.isFinite(z0)
                && Double.isFinite(x1) && Double.isFinite(y1) && Double.isFinite(z1)
                && Double.isFinite(x2) && Double.isFinite(y2) && Double.isFinite(z2)
                && Double.isFinite(x3) && Double.isFinite(y3) && Double.isFinite(z3);
    }

    /** Rewrites the exact installed call site; any other method shape is left unmodified. */
    public static boolean apply(ClassNode target) {
        for (MethodNode method : target.methods) {
            if (!method.name.equals("fromQuad") || !method.desc.equals(FROM_QUAD_DESC)) continue;
            List<AbstractInsnNode> scaffold = matchArrayCall(method);
            if (scaffold == null) break;
            MethodInsnNode call = (MethodInsnNode) scaffold.remove(scaffold.size() - 1);
            for (AbstractInsnNode node : scaffold) method.instructions.remove(node);
            call.owner = "art/arcane/auram/compat/softimprints/SnapshotBoxFinite";
            call.desc = SCALAR_DESC;
            call.itf = false;
            // Twelve doubles now sit on the operand stack together.
            method.maxStack = Math.max(method.maxStack, 2 * COORDINATES);
            return true;
        }
        LogUtils.getLogger().warn("Soft Imprints fromQuad has an unfamiliar shape; leaving its finite check unchanged");
        return false;
    }

    /**
     * Matches {@code bipush 12; newarray double; (dup; <i>; dload 2i; dastore) x12; invokestatic allFinite([D)Z}
     * at the start of the method. Returns the instructions to delete followed by the call, or null.
     */
    private static List<AbstractInsnNode> matchArrayCall(MethodNode method) {
        List<AbstractInsnNode> scaffold = new ArrayList<>();
        AbstractInsnNode node = real(method.instructions.getFirst());
        if (!(node instanceof IntInsnNode size && size.getOpcode() == Opcodes.BIPUSH && size.operand == COORDINATES)) return null;
        scaffold.add(node);
        node = real(node.getNext());
        if (!(node instanceof IntInsnNode array && array.getOpcode() == Opcodes.NEWARRAY && array.operand == Opcodes.T_DOUBLE)) {
            return null;
        }
        scaffold.add(node);
        for (int i = 0; i < COORDINATES; i++) {
            node = real(node.getNext());
            if (node == null || node.getOpcode() != Opcodes.DUP) return null;
            scaffold.add(node);
            node = real(node.getNext());
            if (constant(node) != i) return null;
            scaffold.add(node);
            node = real(node.getNext());
            if (!(node instanceof VarInsnNode load && load.getOpcode() == Opcodes.DLOAD && load.var == 2 * i)) return null;
            node = real(node.getNext());
            if (node == null || node.getOpcode() != Opcodes.DASTORE) return null;
            scaffold.add(node);
        }
        node = real(node.getNext());
        if (!(node instanceof MethodInsnNode call && call.getOpcode() == Opcodes.INVOKESTATIC && call.owner.equals(TARGET)
                && call.name.equals("allFinite") && call.desc.equals("([D)Z"))) {
            return null;
        }
        scaffold.add(node);
        return scaffold;
    }

    private static int constant(AbstractInsnNode node) {
        if (node instanceof InsnNode insn && insn.getOpcode() >= Opcodes.ICONST_0 && insn.getOpcode() <= Opcodes.ICONST_5) {
            return insn.getOpcode() - Opcodes.ICONST_0;
        }
        if (node instanceof IntInsnNode push && push.getOpcode() == Opcodes.BIPUSH) return push.operand;
        return -1;
    }

    private static AbstractInsnNode real(AbstractInsnNode node) {
        while (node != null && node.getOpcode() < 0) node = node.getNext();
        return node;
    }
}
