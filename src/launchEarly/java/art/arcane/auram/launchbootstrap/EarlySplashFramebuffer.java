package art.arcane.auram.launchbootstrap;

import net.minecraftforge.fml.earlydisplay.EarlyFramebuffer;
import net.minecraftforge.fml.earlydisplay.RenderElement;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Type;

import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.util.function.IntBinaryOperator;

import static org.objectweb.asm.Opcodes.*;

final class EarlySplashFramebuffer {
    private static final String FORGE_FRAMEBUFFER = Type.getInternalName(EarlyFramebuffer.class);
    private static final String CLASS = FORGE_FRAMEBUFFER + "AuramProgress";
    private static final String CONTEXT = Type.getDescriptor(RenderElement.DisplayContext.class);
    private static final String CALLBACK = Type.getDescriptor(IntBinaryOperator.class);
    private static final String DRAW = "(II)V";
    private static Constructor<? extends EarlyFramebuffer> constructor;

    private EarlySplashFramebuffer() {}

    // Forge's framebuffer constructor and draw method are package-private. Define the subclass in Forge's module.
    static synchronized Constructor<? extends EarlyFramebuffer> constructor() throws ReflectiveOperationException {
        if (constructor == null) {
            var lookup = MethodHandles.privateLookupIn(EarlyFramebuffer.class, MethodHandles.lookup());
            var type = lookup.defineClass(bytecode()).asSubclass(EarlyFramebuffer.class);
            constructor = type.getConstructor(RenderElement.DisplayContext.class, IntBinaryOperator.class);
        }
        return constructor;
    }

    private static byte[] bytecode() {
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(V17, ACC_PUBLIC | ACC_FINAL | ACC_SUPER, CLASS, null, FORGE_FRAMEBUFFER, null);
        writer.visitField(ACC_PRIVATE | ACC_FINAL, "afterBlit", CALLBACK, null, null).visitEnd();

        var init = writer.visitMethod(ACC_PUBLIC, "<init>", "(" + CONTEXT + CALLBACK + ")V", null, null);
        init.visitCode();
        init.visitVarInsn(ALOAD, 0);
        init.visitVarInsn(ALOAD, 1);
        init.visitMethodInsn(INVOKESPECIAL, FORGE_FRAMEBUFFER, "<init>", "(" + CONTEXT + ")V", false);
        init.visitVarInsn(ALOAD, 0);
        init.visitVarInsn(ALOAD, 2);
        init.visitFieldInsn(PUTFIELD, CLASS, "afterBlit", CALLBACK);
        init.visitInsn(RETURN);
        init.visitMaxs(0, 0);
        init.visitEnd();

        var draw = writer.visitMethod(0, "draw", DRAW, null, null);
        draw.visitCode();
        draw.visitVarInsn(ALOAD, 0);
        draw.visitVarInsn(ILOAD, 1);
        draw.visitVarInsn(ILOAD, 2);
        draw.visitMethodInsn(INVOKESPECIAL, FORGE_FRAMEBUFFER, "draw", DRAW, false);
        draw.visitVarInsn(ALOAD, 0);
        draw.visitFieldInsn(GETFIELD, CLASS, "afterBlit", CALLBACK);
        draw.visitVarInsn(ILOAD, 1);
        draw.visitVarInsn(ILOAD, 2);
        draw.visitMethodInsn(INVOKEINTERFACE, "java/util/function/IntBinaryOperator", "applyAsInt", "(II)I", true);
        draw.visitInsn(POP);
        draw.visitInsn(RETURN);
        draw.visitMaxs(0, 0);
        draw.visitEnd();

        writer.visitEnd();
        return writer.toByteArray();
    }
}
