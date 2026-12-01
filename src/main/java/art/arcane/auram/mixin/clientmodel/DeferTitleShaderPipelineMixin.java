package art.arcane.auram.mixin.clientmodel;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.pipeline.PipelineManager;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.irisshaders.iris.shaderpack.materialmap.NamespacedId;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Iris.class, remap = false)
abstract class DeferTitleShaderPipelineMixin {
    @Unique
    private static final boolean AURAM_DEFER_TITLE_PIPELINE =
            Boolean.parseBoolean(System.getProperty("auram.deferTitleShaderPipeline", "true"));

    @WrapOperation(method = "onLoadingComplete", at = @At(value = "INVOKE",
            target = "Lnet/irisshaders/iris/pipeline/PipelineManager;preparePipeline(Lnet/irisshaders/iris/shaderpack/materialmap/NamespacedId;)Lnet/irisshaders/iris/pipeline/WorldRenderingPipeline;"))
    private static WorldRenderingPipeline auram$prepareOnWorldEntry(PipelineManager manager, NamespacedId dimension,
                                                                   Operation<WorldRenderingPipeline> original) {
        // Iris discards this return value. Its world renderer prepares the current dimension on entry.
        return AURAM_DEFER_TITLE_PIPELINE && Minecraft.getInstance().level == null
                ? null : original.call(manager, dimension);
    }
}
