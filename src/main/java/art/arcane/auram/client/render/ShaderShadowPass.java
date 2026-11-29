package art.arcane.auram.client.render;

import net.irisshaders.iris.api.v0.IrisApi;

import java.util.function.BooleanSupplier;

public final class ShaderShadowPass {
    private static final BooleanSupplier ACTIVE = bindShadowPass();

    private ShaderShadowPass() {}

    public static boolean isActive() {
        return ACTIVE.getAsBoolean();
    }

    private static BooleanSupplier bindShadowPass() {
        try {
            // Keep the optional Iris API out of the rendered class's mixin bytecode.
            return IrisApi.getInstance()::isRenderingShadowPass;
        } catch (NoClassDefFoundError missingShaderApi) {
            return () -> false;
        }
    }
}
