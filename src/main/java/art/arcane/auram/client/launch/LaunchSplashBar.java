package art.arcane.auram.client.launch;

import net.minecraft.client.gui.GuiGraphics;

public final class LaunchSplashBar {
    private LaunchSplashBar() {}

    public static void draw(GuiGraphics graphics, int width, int top, int bottom, int alpha) {
        if (width <= 0 || bottom <= top || alpha <= 0) return;
        graphics.fill(0, top, width, bottom, (alpha << 24) | 0x505050);
        int right = Math.round(width * LaunchProgress.value());
        if (right > 0) graphics.fill(0, top, right, bottom, (alpha << 24) | 0xFFFFFF);
    }
}
