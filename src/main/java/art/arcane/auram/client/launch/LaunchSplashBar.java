package art.arcane.auram.client.launch;

import net.minecraft.client.gui.GuiGraphics;

public final class LaunchSplashBar {
    private LaunchSplashBar() {}

    public static void draw(GuiGraphics graphics, int width, int height, int alpha) {
        int right = Math.round(width * LaunchProgress.value());
        if (right > 0 && alpha > 0) {
            graphics.fill(0, height - 1, right, height, (alpha << 24) | 0xFFFFFF);
        }
    }
}
