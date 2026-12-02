package art.arcane.auram.client.settings;

import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class SettingsTabs {
    public static final int HEIGHT = 24;
    public static final int TEXT = 0xffe2edf0;
    public static final int MUTED = 0xff9eb4be;
    public static final int ACCENT = 0xff9ce1e1;
    public static final int SELECTED = 0xff24454e;
    private static final int TAB_WIDTH = 82;

    private final List<Component> labels;
    private int selected;
    private long changed = -500;

    public SettingsTabs(List<Component> labels) {
        this.labels = List.copyOf(labels);
    }

    public void select(int index) {
        if (selected == index) return;
        selected = index;
        changed = Util.getMillis();
    }

    public int at(double x, double y) {
        return x >= 0 && x < labels.size() * TAB_WIDTH && y >= 0 && y < HEIGHT ? (int) x / TAB_WIDTH : -1;
    }

    public EditBox search(Font font, int width, Component hint) {
        int left = labels.size() * TAB_WIDTH + 2;
        return new SettingsSearchBox(font, left, 2, width - left - 2, HEIGHT - 5, hint);
    }

    public void render(GuiGraphics graphics, Font font, int width, int x, int y) {
        graphics.fill(0, 0, width, HEIGHT, 0xff13242d);
        graphics.fill(0, HEIGHT - 1, width, HEIGHT, 0xff37505a);
        int hovered = at(x, y);
        for (int i = 0; i < labels.size(); i++) {
            button(graphics, font, i * TAB_WIDTH, 0, TAB_WIDTH, HEIGHT - 1, labels.get(i), selected == i, hovered == i);
        }
    }

    public void fade(GuiGraphics graphics, int width, int height) {
        int alpha = Math.round(214 * (1 - ease(Util.getMillis() - changed)));
        if (alpha > 0) graphics.fill(0, HEIGHT, width, height, 200, alpha << 24 | 0x101a20);
    }

    public static float ease(long elapsed) {
        if (elapsed <= 0) return 0;
        if (elapsed >= 500) return 1;
        return (float) ((1 - Math.pow(2, -10 * elapsed / 500.0)) / (1 - Math.pow(2, -10)));
    }

    public static void button(GuiGraphics graphics, Font font, int x, int y, int w, int h,
                              Component label, boolean selected, boolean hover) {
        if (selected || hover) graphics.fill(x, y, x + w, y + h, hover ? 0xff31535e : SELECTED);
        if (selected) graphics.fill(x + 4, y + h - 1, x + w - 4, y + h, ACCENT);
        graphics.drawCenteredString(font, font.plainSubstrByWidth(label.getString(), Math.max(1, w - 5)),
                x + w / 2, y + (h - font.lineHeight) / 2 + 1, selected || hover ? TEXT : MUTED);
    }
}
