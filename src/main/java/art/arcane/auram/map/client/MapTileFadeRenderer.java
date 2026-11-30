package art.arcane.auram.map.client;

import art.arcane.auram.client.MinimapFeather;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;

import java.util.function.Consumer;

public final class MapTileFadeRenderer {
    private MapTileFadeRenderer() {}

    public static boolean draw(MapTerrainTransition transition, GuiGraphics graphics, int x, int y,
                               int width, int height, int shade) {
        if (!MinimapFeather.isLoaded() || !transition.active(System.nanoTime())) return false;
        drawQuad(graphics, x, y, width, height, shade, draw -> transition.draw(0F, 0F, 1F, draw));
        return true;
    }

    public static boolean drawChunks(MapChunkFade fade, MapChunkFadeTexture texture, GuiGraphics graphics,
                                     int x, int y, int width, int height, int shade) {
        long now = System.nanoTime();
        if (!MinimapFeather.isLoaded() || !texture.active(fade, now)) return false;
        drawQuad(graphics, x, y, width, height, shade, draw -> texture.draw(fade, now, draw));
        return true;
    }

    private static void drawQuad(GuiGraphics graphics, int x, int y, int width, int height, int shade,
                                 Consumer<Runnable> blend) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        MinimapFeather.use(0.5F, 0.5F, 0.5F, false, shade / 255F);
        var pose = graphics.pose().last().pose();
        var buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        buffer.vertex(pose, x, y + height, 0).color(-1).uv(0, 1).endVertex();
        buffer.vertex(pose, x + width, y + height, 0).color(-1).uv(1, 1).endVertex();
        buffer.vertex(pose, x + width, y, 0).color(-1).uv(1, 0).endVertex();
        buffer.vertex(pose, x, y, 0).color(-1).uv(0, 0).endVertex();
        blend.accept(() -> BufferUploader.drawWithShader(buffer.end()));
    }
}
