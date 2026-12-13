package art.arcane.auram.client.lodestone;

import com.mojang.blaze3d.shaders.AbstractUniform;
import org.joml.Matrix4f;
import org.junit.Test;

import static org.junit.Assert.*;

public class BatchMatrixStackTest {
    @Test
    public void nestedCopiesPreserveTheOuterSnapshot() {
        var stack = new BatchMatrixStack();
        stack.enter();
        var original = new Matrix4f().translation(1, 2, 3);
        var outer = stack.copy(original);
        try {
            stack.enter();
            try {
                assertNotSame(outer, stack.copy(new Matrix4f().scaling(5)));
                throw new IllegalStateException();
            } finally {
                stack.leave();
            }
        } catch (IllegalStateException expected) {
            assertEquals(original, outer);
            assertSame(outer, stack.copy(new Matrix4f()));
        } finally {
            stack.leave();
        }
    }

    @Test
    public void retainingUniformAndOverflowGetOwnedMatrices() {
        var stack = new BatchMatrixStack();
        stack.enter();
        var source = new Matrix4f().scaling(3);
        var retaining = new AbstractUniform() {
            Matrix4f value;
            @Override public void set(Matrix4f matrix) { value = matrix; }
        };
        retaining.set(stack.copyForUpload(source, retaining));
        stack.copyForUpload(new Matrix4f(), new AbstractUniform());
        assertEquals(source, retaining.value);
        for (int depth = 2; depth <= 5; depth++) stack.enter();
        assertNotSame(stack.copy(source), stack.copy(source));
        for (int depth = 5; depth > 0; depth--) stack.leave();
    }
}
