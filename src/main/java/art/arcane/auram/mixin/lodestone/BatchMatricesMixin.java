package art.arcane.auram.mixin.lodestone;

import art.arcane.auram.client.lodestone.BatchMatrixStack;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.shaders.AbstractUniform;
import java.util.Collection;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import team.lodestar.lodestone.handlers.RenderHandler;

@Mixin(value = RenderHandler.class, remap = false)
abstract class BatchMatricesMixin {
    @Unique private static final String LAYER = "endBatches(Lteam/lodestar/lodestone/handlers/RenderHandler$LodestoneRenderLayer;)V";
    @Unique private static final String TYPES = "endBatches(Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Ljava/util/Collection;)V";
    @Unique private static final ThreadLocal<BatchMatrixStack> auram$modelViews = ThreadLocal.withInitial(BatchMatrixStack::new);
    @Unique private static final ThreadLocal<BatchMatrixStack> auram$projections = ThreadLocal.withInitial(BatchMatrixStack::new);

    @WrapMethod(method = LAYER)
    private static void auram$flushLayer(RenderHandler.LodestoneRenderLayer layer, Operation<Void> original) {
        BatchMatrixStack stack = auram$modelViews.get();
        stack.enter();
        try {
            original.call(layer);
        } finally {
            stack.leave();
        }
    }

    @Redirect(method = LAYER, at = @At(value = "NEW", target = "org/joml/Matrix4f"))
    private static Matrix4f auram$saveModelView(Matrix4fc source) {
        return auram$modelViews.get().copy(source);
    }

    @WrapMethod(method = TYPES)
    private static void auram$flushTypes(MultiBufferSource.BufferSource buffers, Collection<RenderType> types, Operation<Void> original) {
        BatchMatrixStack stack = auram$projections.get();
        stack.enter();
        try {
            original.call(buffers, types);
        } finally {
            stack.leave();
        }
    }

    @ModifyExpressionValue(method = TYPES, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/client/renderer/ShaderInstance;safeGetUniform(Ljava/lang/String;)Lcom/mojang/blaze3d/shaders/AbstractUniform;"))
    private static AbstractUniform auram$rememberSink(AbstractUniform sink, @Share("sink") LocalRef<AbstractUniform> target) {
        target.set(sink);
        return sink;
    }

    @Redirect(method = TYPES, at = @At(value = "NEW", target = "org/joml/Matrix4f"))
    private static Matrix4f auram$copyProjection(Matrix4fc source, @Share("sink") LocalRef<AbstractUniform> target) {
        return auram$projections.get().copyForUpload(source, target.get());
    }
}
