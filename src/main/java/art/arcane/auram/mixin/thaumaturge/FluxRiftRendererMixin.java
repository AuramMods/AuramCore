package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.client.FluxRiftMesh;
import com.leclowndu93150.thaumaturge.client.effect.LateWorldRenderQueue.OwnShaderGeometry;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.leclowndu93150.thaumaturge.client.entity.FluxRiftRenderer", remap = false)
abstract class FluxRiftRendererMixin {
    @Shadow @Final private static RenderType RIFT_CORE_TYPE;
    @Shadow @Final private static ResourceLocation END_PORTAL;

    @WrapOperation(method = "render(Lcom/leclowndu93150/thaumaturge/content/entity/EntityFluxRift;FF"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/leclowndu93150/thaumaturge/client/effect/LateWorldRenderQueue;"
                    + "drawOwnShader(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
                    + "Lnet/minecraft/client/renderer/RenderType;Lcom/leclowndu93150/thaumaturge/client/effect/"
                    + "LateWorldRenderQueue$OwnShaderGeometry;)V"))
    private void auram$drawWithWorldDepth(PoseStack pose, MultiBufferSource buffers, RenderType type,
                                         OwnShaderGeometry geometry, Operation<Void> original) {
        var iris = IrisApi.getInstance();
        String pack = Iris.getCurrentPackName();
        if (!iris.isShaderPackInUse()
                || !("AuramBliss".equalsIgnoreCase(pack) || "AuramBliss.zip".equalsIgnoreCase(pack))) {
            original.call(pose, buffers, type, geometry);
            return;
        }

        // The inflated additive shells belonged to the late pass, including the no-depth revealing pass.
        if (type == RIFT_CORE_TYPE && !iris.isRenderingShadowPass()) {
            FluxRiftMesh.write(pose, buffers, END_PORTAL, geometry);
        }
    }
}
