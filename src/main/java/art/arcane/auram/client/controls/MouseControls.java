package art.arcane.auram.client.controls;

import art.arcane.auram.mixin.controls.SliderValueAccess;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.ArrayList;
import java.util.List;

import static art.arcane.auram.client.controls.InputControlsScreen.*;

final class MouseControls {
    private static final int TOP = 32;
    private static final int HEIGHT = 27;
    private final List<Row> rows = new ArrayList<>();
    private final Minecraft client;

    private record Row(String name, AbstractWidget widget) {}

    MouseControls(Minecraft client, int width) {
        this.client = client;
        var options = client.options;
        var values = new ArrayList<>(List.of(options.sensitivity(), options.invertYMouse(), options.mouseWheelSensitivity(),
                options.discreteMouseScroll(), options.touchscreen()));
        if (InputConstants.isRawMouseInputSupported()) values.add(options.rawMouseInput());
        int widgetWidth = Math.min(184, width / 2 - 18);
        for (var option : values) {
            var widget = option.createButton(options, width - widgetWidth - 14, TOP + rows.size() * HEIGHT + 3, widgetWidth);
            rows.add(new Row(option.toString(), widget));
        }
    }

    List<AbstractWidget> widgets() {
        return rows.stream().map(Row::widget).toList();
    }

    void visible(boolean active) {
        for (var row : rows) {
            row.widget().visible = active;
            row.widget().active = active;
        }
    }

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY, int width) {
        var tooltip = (net.minecraft.client.gui.components.Tooltip) null;
        for (var row : rows) {
            var widget = row.widget();
            int x = widget.getX();
            int y = widget.getY();
            int widgetWidth = widget.getWidth();
            graphics.fill(0, y + 23, width, y + 24, 0xff29404a);
            graphics.drawString(font, font.plainSubstrByWidth(row.name(), x - 26), 14, y + 6, TEXT_COLOR);
            boolean hover = widget.isMouseOver(mouseX, mouseY);
            boolean highlight = hover || widget.isFocused();
            Component value = formattedValue(widget.getMessage());
            if (widget instanceof AbstractSliderButton) {
                double position = ((SliderValueAccess) widget).auram$position();
                int thumb = x + 3 + (int) Math.round((widgetWidth - 7) * position);
                graphics.fill(x, y, x + widgetWidth, y + 20, 0xff172b35);
                graphics.fill(x + 3, y + 15, x + widgetWidth - 3, y + 17, 0xff345660);
                graphics.fill(x + 3, y + 15, thumb, y + 17, 0xff6aabb7);
                graphics.fill(thumb - 2, y + 12, thumb + 2, y + 19, highlight ? ACCENT : 0xff76b8c0);
            } else {
                graphics.fill(x, y, x + widgetWidth, y + 20, highlight ? ACCENT_FILL : 0xff172b35);
            }
            graphics.drawCenteredString(font, value, x + widgetWidth / 2, y + (widget instanceof AbstractSliderButton ? 2 : 6), TEXT_COLOR);
            if (highlight) graphics.renderOutline(x, y, widgetWidth, 20, 0xff638a95);
            if (hover && widget.getTooltip() != null) tooltip = widget.getTooltip();
        }
        if (tooltip != null) graphics.renderTooltip(font, tooltip.toCharSequence(client), mouseX, mouseY);
    }

    private static Component formattedValue(Component message) {
        if (message.getContents() instanceof TranslatableContents translated) {
            Object[] args = translated.getArgs();
            if (args.length == 2 && args[1] instanceof Component component) return component;
            if (args.length == 2 && args[1] != null) return Component.literal(args[1].toString());
        }
        return message;
    }
}
