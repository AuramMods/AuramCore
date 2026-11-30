package art.arcane.auram.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.Toast;

public final class ToastAppearance {
    public static final float SCALE = 0.7F;
    public static final int BOOK_TITLE = 0xFFD9C5FF;
    public static final int DETAIL_TEXT = 0xFFF2F1F5;
    private static final int OUTLINE = 0xFF101116;
    private static final int BACKGROUND = 0xFF202128;
    private static final int TOP_EDGE = 0xFF363945;

    private ToastAppearance() {}

    public static boolean usesCompactLayout(Toast toast) {
        return toast instanceof AdvancementToast
                || toast.getClass().getName().equals("vazkii.patchouli.client.base.ClientAdvancements$LexiconToast");
    }

    public static void drawBackground(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x + 1, y, x + width - 1, y + height, OUTLINE);
        graphics.fill(x, y + 1, x + width, y + height - 1, OUTLINE);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, BACKGROUND);
        graphics.fill(x + 2, y + 1, x + width - 2, y + 2, TOP_EDGE);
    }
}
