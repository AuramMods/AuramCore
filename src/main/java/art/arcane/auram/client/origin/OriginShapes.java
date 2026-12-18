package art.arcane.auram.client.origin;

import art.arcane.auram.Auram;
import art.arcane.auram.client.origin.OriginDialog.Bounds;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.io.IOException;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class OriginShapes {
    private static final int CORNER_POINTS = 7;
    private static final int POINTS = 4 * CORNER_POINTS;
    private static final float[] COS = new float[POINTS];
    private static final float[] SIN = new float[POINTS];
    private static ShaderInstance previewShader;

    static {
        for (int i = 0; i < POINTS; i++) {
            double angle = Math.PI + Math.PI / 2 * (i / CORNER_POINTS + (i % CORNER_POINTS) / (CORNER_POINTS - 1.0));
            COS[i] = (float) Math.cos(angle);
            SIN[i] = (float) Math.sin(angle);
        }
    }

    private OriginShapes() {}

    @SubscribeEvent
    public static void registerShader(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(Auram.MODID, "origin_preview"), DefaultVertexFormat.POSITION_TEX),
                shader -> previewShader = shader);
    }

    static void gradient(GuiGraphics graphics, Bounds bounds, int radius, int top, int bottom) {
        if (bounds.width() <= 0 || bounds.height() <= 0 || (top >>> 24 | bottom >>> 24) == 0) return;
        var perimeter = new Perimeter(bounds, radius);
        var matrix = graphics.pose().last().pose();
        setup(graphics);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        colorVertex(buffer, matrix, bounds.x() + bounds.width() * 0.5F, bounds.y() + bounds.height() * 0.5F,
                blend(top, bottom, 0.5F));
        for (int i = 0; i <= POINTS; i++) {
            int point = i % POINTS;
            float y = perimeter.y(point);
            colorVertex(buffer, matrix, perimeter.x(point), y, blend(top, bottom, (y - bounds.y()) / bounds.height()));
        }
        finish();
    }

    static void outline(GuiGraphics graphics, Bounds bounds, int radius, int color) {
        if (bounds.width() < 3 || bounds.height() < 3 || color >>> 24 == 0) return;
        var outer = new Perimeter(bounds, radius);
        var inner = new Perimeter(bounds.inset(1), radius - 1);
        var matrix = graphics.pose().last().pose();
        setup(graphics);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= POINTS; i++) {
            int point = i % POINTS;
            colorVertex(buffer, matrix, outer.x(point), outer.y(point), color);
            colorVertex(buffer, matrix, inner.x(point), inner.y(point), color);
        }
        finish();
    }

    static void artwork(GuiGraphics graphics, ResourceLocation texture, Bounds bounds, int radius,
                        float leftU, float topV, float spanU, float spanV, float opacity, float blur) {
        if (bounds.width() <= 0 || bounds.height() <= 0 || opacity <= 0) return;
        var perimeter = new Perimeter(bounds, radius);
        var matrix = graphics.pose().last().pose();
        setup(graphics);
        RenderSystem.setShaderTexture(0, texture);
        if (blur > 0 && previewShader != null) {
            previewShader.safeGetUniform("BlurStep").set(blur);
            previewShader.safeGetUniform("Opacity").set(opacity);
            RenderSystem.setShader(() -> previewShader);
        } else {
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderColor(1, 1, 1, opacity);
        }
        var buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(matrix, bounds.x() + bounds.width() * 0.5F, bounds.y() + bounds.height() * 0.5F, 0)
                .uv(leftU + spanU * 0.5F, topV + spanV * 0.5F).endVertex();
        for (int i = 0; i <= POINTS; i++) {
            int point = i % POINTS;
            float x = perimeter.x(point);
            float y = perimeter.y(point);
            buffer.vertex(matrix, x, y, 0).uv(leftU + spanU * (x - bounds.x()) / bounds.width(),
                    topV + spanV * (y - bounds.y()) / bounds.height()).endVertex();
        }
        finish();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    static int blend(int start, int target, float progress) {
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = start >>> shift & 255;
            int b = target >>> shift & 255;
            result |= Math.round(a + (b - a) * progress) << shift;
        }
        return result;
    }

    private static void colorVertex(BufferBuilder buffer, Matrix4f matrix, float x, float y, int argb) {
        buffer.vertex(matrix, x, y, 0).color(argb >>> 16 & 255, argb >>> 8 & 255, argb & 255, argb >>> 24).endVertex();
    }

    private static void setup(GuiGraphics graphics) {
        graphics.flush();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static void finish() {
        Tesselator.getInstance().end();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    private record Perimeter(Bounds bounds, float radius) {
        Perimeter(Bounds bounds, int radius) {
            this(bounds, Math.max(0, Math.min(radius, Math.min(bounds.width(), bounds.height()) * 0.5F)));
        }

        float x(int point) {
            int corner = point / CORNER_POINTS;
            float center = corner == 1 || corner == 2 ? bounds.right() - radius : bounds.x() + radius;
            return center + radius * COS[point];
        }

        float y(int point) {
            float center = point / CORNER_POINTS < 2 ? bounds.y() + radius : bounds.bottom() - radius;
            return center + radius * SIN[point];
        }
    }
}
