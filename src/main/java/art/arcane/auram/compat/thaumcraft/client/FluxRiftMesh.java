package art.arcane.auram.compat.thaumcraft.client;

import com.leclowndu93150.thaumaturge.client.effect.LateWorldRenderQueue.OwnShaderGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;

public final class FluxRiftMesh {
    private FluxRiftMesh() {}

    public static void write(PoseStack pose, MultiBufferSource buffers, ResourceLocation texture,
                             OwnShaderGeometry geometry) {
        write(pose, buffers, texture, geometry, 0xFFFFFFFF);
    }

    public static void write(PoseStack pose, MultiBufferSource buffers, ResourceLocation texture,
                             OwnShaderGeometry geometry, int color) {
        var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture, false));
        geometry.write(pose.last(), new VertexConsumerWrapper(buffer) {
            @Override
            public void endVertex() {
                // The original writer supplies positions only. Bliss derives the face normal per fragment.
                parent.color(color).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(LightTexture.FULL_BRIGHT).normal(0f, 1f, 0f).endVertex();
            }
        });
    }
}
