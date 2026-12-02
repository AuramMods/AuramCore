package art.arcane.auram.client.settings;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

public final class SettingsSearchBox extends EditBox {
    private final int topInset;
    private final int boxHeight;

    public SettingsSearchBox(Font font, int x, int y, int width, int height, Component hint) {
        super(font, x + 6, y + (height - font.lineHeight) / 2 + 1, width - 12, font.lineHeight + 1, hint);
        topInset = getY() - y;
        boxHeight = height;
        setBordered(false);
        setTextColor(SettingsTabs.TEXT);
        setHint(hint.copy().withStyle(style -> style.withColor(SettingsTabs.MUTED & 0xffffff)));
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int left = getX() - 6;
        int top = getY() - topInset;
        int right = getX() + getWidth() + 6;
        graphics.fill(left, top, right, top + boxHeight, isFocused() ? 0xff203b46 : 0xff192e39);
        graphics.fill(left, top + boxHeight - 1, right, top + boxHeight, isFocused() ? SettingsTabs.ACCENT : 0xff385661);
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isMouseOver(double x, double y) {
        int top = getY() - topInset;
        return visible && active && x >= getX() - 6 && x < getX() + getWidth() + 6
                && y >= top && y < top + boxHeight;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (!isMouseOver(x, y)) return false;
        return super.mouseClicked(Math.max(getX(), Math.min(getX() + getWidth() - 1, x)), getY() + 1, button);
    }
}
