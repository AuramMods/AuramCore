package art.arcane.auram.client;

import art.arcane.auram.Auram;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL14;

import java.io.IOException;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class GuiLayerComposite {
    private static ShaderInstance shader;

    private GuiLayerComposite() {}

    @SubscribeEvent
    public static void registerShader(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                new ResourceLocation(Auram.MODID, "minimap_composite"), DefaultVertexFormat.POSITION_TEX),
                loaded -> shader = loaded);
    }

    public static boolean ready() {
        return shader != null;
    }

    public static void draw(GuiGraphics graphics, int texture, float width, float top, float bottom, float opacity) {
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
        RenderSystem.blendFuncSeparate(GL14.GL_ONE, GL14.GL_ONE_MINUS_SRC_ALPHA,
                GL14.GL_ONE, GL14.GL_ONE_MINUS_SRC_ALPHA);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        shader.safeGetUniform("Opacity").set(opacity);
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, texture);
        var pose = graphics.pose().last().pose();
        var tessellator = Tesselator.getInstance();
        var buffer = tessellator.getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(pose, 0, top, 0).uv(0, 1).endVertex();
        buffer.vertex(pose, 0, bottom, 0).uv(0, 0).endVertex();
        buffer.vertex(pose, width, bottom, 0).uv(1, 0).endVertex();
        buffer.vertex(pose, width, top, 0).uv(1, 1).endVertex();
        tessellator.end();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
    }
}
