package art.arcane.auram.client.menu;

import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;

public record SettingsViewport(int x, int y, int width, int height, int nativeWidth, int nativeHeight, double scale) {
    // Render-thread state. Only scissor and tooltip calls on the borrowed graphics use the pane coordinates.
    private static @Nullable RenderScope scope;

    static SettingsViewport fit(int x, int y, int width, int height, int minimumWidth, int minimumHeight) {
        double scale = Math.min(1, Math.min(width / (double) minimumWidth, height / (double) minimumHeight));
        return new SettingsViewport(x, y, width, height,
                Math.max(minimumWidth, (int) Math.floor(width / scale)),
                Math.max(minimumHeight, (int) Math.floor(height / scale)), scale);
    }

    static void render(GuiGraphics graphics, SettingsViewport viewport, Runnable draw) {
        graphics.enableScissor(viewport.x, viewport.y, viewport.x + viewport.width, viewport.y + viewport.height);
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(viewport.x, viewport.y, 0);
        pose.scale((float) viewport.scale, (float) viewport.scale, 1);
        var previous = scope;
        scope = new RenderScope(graphics, viewport);
        try {
            draw.run();
        } finally {
            scope = previous;
            pose.popPose();
            graphics.disableScissor();
        }
    }

    public static @Nullable SettingsViewport rendering(GuiGraphics graphics) {
        return scope == null || scope.graphics != graphics ? null : scope.viewport;
    }

    public int screenX(int nativeX) {
        return x + (int) Math.round(nativeX * scale);
    }

    public int screenY(int nativeY) {
        return y + (int) Math.round(nativeY * scale);
    }

    double localX(double mouseX) {
        return (mouseX - x) / scale;
    }

    double localY(double mouseY) {
        return (mouseY - y) / scale;
    }

    boolean contains(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + nativeWidth * scale
                && mouseY >= y && mouseY < y + nativeHeight * scale;
    }

    private record RenderScope(GuiGraphics graphics, SettingsViewport viewport) {}
}
