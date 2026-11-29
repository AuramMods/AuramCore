package art.arcane.auram.client.menu;

import art.arcane.auram.client.GuiLayerComposite;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

public final class AdaptBookLayer {
    private static AdaptBookAnimation.Frame transform;
    private final int[] viewport = new int[4];
    private TextureTarget target;

    public static boolean capturing() {
        return transform != null;
    }

    public static ScreenRectangle transformScissor(ScreenRectangle rect) {
        var frame = transform;
        if (frame == null) return rect;
        int x = (int) Math.floor(frame.screenX(rect.left()));
        int y = (int) Math.floor(frame.screenY(rect.top()));
        int right = (int) Math.ceil(frame.screenX(rect.right()));
        int bottom = (int) Math.ceil(frame.screenY(rect.bottom()));
        return new ScreenRectangle(x, y, Math.max(0, right - x), Math.max(0, bottom - y));
    }

    void draw(GuiGraphics graphics, AdaptBookAnimation.Frame frame, Runnable render) {
        var main = Minecraft.getInstance().getMainRenderTarget();
        int width = main.viewWidth;
        int height = main.viewHeight;
        if (width < 1 || height < 1) return;
        graphics.flush();
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        int read = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int write = GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        var pose = graphics.pose();
        pose.pushPose();
        try {
            if (target == null || target.width != width || target.height != height) {
                close();
                target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
                target.setClearColor(0, 0, 0, 0);
            }
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);
            transform = frame;
            RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
            RenderSystem.defaultBlendFunc();
            pose.translate(frame.x(), frame.y(), 0);
            pose.scale(frame.scale(), frame.scale(), 1);
            render.run();
            graphics.flush();
        } finally {
            transform = null;
            pose.popPose();
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, write);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        }

        // Clip the final image at the menu bar, after the book and its trim have been transformed.
        graphics.enableScissor(0, AuramMenu.BAR_HEIGHT, graphics.guiWidth(), graphics.guiHeight());
        try {
            GuiLayerComposite.draw(graphics, target.getColorTextureId(), graphics.guiWidth(), 0,
                    graphics.guiHeight(), frame.opacity());
        } finally {
            graphics.disableScissor();
        }
    }

    void close() {
        if (target == null) return;
        int read = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int write = GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            target.destroyBuffers();
            target = null;
        } finally {
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, write);
        }
    }
}
