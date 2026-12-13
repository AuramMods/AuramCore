package art.arcane.auram.client.lodestone;

import com.mojang.blaze3d.shaders.AbstractUniform;
import com.mojang.blaze3d.shaders.Uniform;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Temporary copies for nested Lodestone flushes on one rendering thread. */
public final class BatchMatrixStack {
    private final Matrix4f[] matrices = new Matrix4f[4];
    private int depth;

    public void enter() {
        depth++;
    }

    public void leave() {
        depth--;
    }

    public Matrix4f copyForUpload(Matrix4fc source, AbstractUniform sink) {
        // Uniform.set(Matrix4f) copies immediately. The vanilla dummy is a plain no-op AbstractUniform.
        if (sink instanceof Uniform || (sink != null && sink.getClass() == AbstractUniform.class)) return copy(source);
        return new Matrix4f(source);
    }

    public Matrix4f copy(Matrix4fc source) {
        if (depth > matrices.length) return new Matrix4f(source);
        int index = depth - 1;
        Matrix4f matrix = matrices[index];
        if (matrix == null) {
            matrix = new Matrix4f();
            matrices[index] = matrix;
        }
        return matrix.set(source);
    }
}
