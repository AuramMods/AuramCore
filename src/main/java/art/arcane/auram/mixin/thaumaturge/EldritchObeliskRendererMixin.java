package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.client.FluxRiftMesh;
import com.leclowndu93150.thaumaturge.client.effect.LateWorldRenderQueue.OwnShaderGeometry;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.uniforms.CapturedRenderingState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.TheEndPortalRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.leclowndu93150.thaumaturge.client.render.blockentity.EldritchObeliskRenderer", remap = false)
abstract class EldritchObeliskRendererMixin {
    private static final int AURAM_BLISS_OBELISK = 503;

    @WrapOperation(method = "render(Lcom/leclowndu93150/thaumaturge/content/eldritch/block/BlockEntityEldritchObelisk;"
            + "FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/leclowndu93150/thaumaturge/client/render/blockentity/EldritchPortalSurface;"
                            + "draw(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
                            + "Lcom/leclowndu93150/thaumaturge/client/effect/LateWorldRenderQueue$OwnShaderGeometry;)V"))
    private void auram$drawWithWorldDepth(PoseStack pose, MultiBufferSource buffers, OwnShaderGeometry geometry,
                                         Operation<Void> original) {
        String pack = Iris.getCurrentPackName();
        if (IrisApi.getInstance().isShaderPackInUse()
                && ("AuramBliss".equalsIgnoreCase(pack) || "AuramBliss.zip".equalsIgnoreCase(pack))
                && CapturedRenderingState.INSTANCE.getCurrentRenderedBlockEntity() == AURAM_BLISS_OBELISK) {
            // Bliss reserves black vertices on this block entity for the procedural column.
            FluxRiftMesh.write(pose, buffers, TheEndPortalRenderer.END_PORTAL_LOCATION, geometry, 0xFF000000);
        } else {
            original.call(pose, buffers, geometry);
        }
    }
}
