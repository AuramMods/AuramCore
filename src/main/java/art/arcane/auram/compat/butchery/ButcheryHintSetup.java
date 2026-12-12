package art.arcane.auram.compat.butchery;

import net.minecraftforge.coremod.api.ASMAPI;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class ButcheryHintSetup {
    private static final String RENDER_SYSTEM = "com/mojang/blaze3d/systems/RenderSystem";

    public static void moveIntoDrawBranch(ClassNode overlay) {
        for (MethodNode method : overlay.methods) {
            if (!method.name.equals("eventHandler")) continue;
            var start = ASMAPI.findFirstMethodCall(method, ASMAPI.MethodType.STATIC, RENDER_SYSTEM, "disableDepthTest", "()V");
            var end = ASMAPI.findFirstMethodCall(method, ASMAPI.MethodType.STATIC, RENDER_SYSTEM, "setShaderColor", "(FFFF)V");
            var graphics = ASMAPI.findFirstMethodCall(method, ASMAPI.MethodType.VIRTUAL,
                    "net/minecraftforge/client/event/RenderGuiEvent$Pre", "getGuiGraphics", "()Lnet/minecraft/client/gui/GuiGraphics;");
            if (start == null || end == null || graphics == null) return;
            AbstractInsnNode eventLoad = graphics.getPrevious();
            while (eventLoad != null && eventLoad.getOpcode() < 0) eventLoad = eventLoad.getPrevious();
            if (!(eventLoad instanceof VarInsnNode load) || load.getOpcode() != Opcodes.ALOAD || load.var != 0
                    || method.instructions.indexOf(start) >= method.instructions.indexOf(end)
                    || method.instructions.indexOf(end) >= method.instructions.indexOf(eventLoad)) return;

            // Move the original calls, including Butchery's shader supplier, behind the
            // last visibility test. Keep jump targets, stack frames and the restore tail in place.
            InsnList setup = new InsnList();
            AbstractInsnNode after = end.getNext();
            for (AbstractInsnNode node = start; node != after;) {
                AbstractInsnNode next = node.getNext();
                if (node.getOpcode() >= 0) {
                    method.instructions.remove(node);
                    setup.add(node);
                }
                node = next;
            }
            method.instructions.insertBefore(eventLoad, setup);
        }
    }

    private ButcheryHintSetup() {}
}
