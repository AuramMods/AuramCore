package art.arcane.auram.client.controls;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

final class ControlsExportScreen extends Screen {
    private static final String TEXT = InputControlsScreen.TEXT + "export.";
    private static final int ROW = 25;
    private final ControlsExport export;
    private final Runnable confirm;
    private int scroll;
    private int listTop;

    ControlsExportScreen(ControlsExport export, Runnable confirm) {
        super(Component.translatable(TEXT + "title"));
        this.export = export;
        this.confirm = confirm;
    }

    @Override
    protected void init() {
        var cancel = addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
                .bounds(width / 2 - 105, height - 34, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable(TEXT + "write"), button -> {
            onClose();
            confirm.run();
        }).bounds(width / 2 + 5, height - 34, 100, 20).build());
        setInitialFocus(cancel);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xf0101d25);
        graphics.drawCenteredString(font, title, width / 2, 14, InputControlsScreen.TEXT_COLOR);
        var mode = Component.translatable(TEXT + (export.mode() == ControlsExport.Mode.PLAYER ? "player" : "effective"));
        graphics.drawCenteredString(font, Component.translatable(TEXT + "destination", mode), width / 2, 32, InputControlsScreen.ACCENT);
        int removed = 0;
        int unbound = 0;
        for (var change : export.changes()) {
            if (change.after() == null) removed++;
            else if (!change.after().bound()) unbound++;
        }
        listTop = 51;
        var summary = Component.translatable(TEXT + "changes", export.changes().size(), removed, unbound);
        for (var line : font.split(summary, width - 28)) {
            graphics.drawCenteredString(font, line, width / 2, listTop, InputControlsScreen.MUTED);
            listTop += font.lineHeight;
        }
        listTop += 9;
        int bottom = height - 44;
        var changes = export.changes();
        graphics.fill(12, listTop - 1, width - 12, listTop, 0xff47616b);
        graphics.enableScissor(12, listTop, width - 12, bottom);
        var tooltip = List.<Component>of();
        for (int i = scroll / ROW; i < changes.size(); i++) {
            int y = listTop + i * ROW - scroll;
            if (y >= bottom) break;
            var change = changes.get(i);
            var action = Component.translatable(change.id());
            boolean risk = change.after() == null || !change.after().bound();
            var sequence = Component.translatable(TEXT + "change", label(change.before()), label(change.after()));
            if ((i & 1) == 0) graphics.fill(12, y, width - 12, y + ROW, 0xff192b34);
            graphics.drawString(font, font.plainSubstrByWidth(action.getString(), width - 39), 18, y + 3, InputControlsScreen.TEXT_COLOR);
            graphics.drawString(font, font.plainSubstrByWidth(sequence.getString(), width - 39), 18, y + 13,
                    risk ? InputControlsScreen.CONFLICT : InputControlsScreen.MUTED);
            if (mouseX >= 12 && mouseX < width - 12 && mouseY >= Math.max(listTop, y) && mouseY < Math.min(y + ROW, bottom)) {
                tooltip = List.of(action, sequence);
            }
        }
        if (changes.isEmpty()) graphics.drawCenteredString(font, Component.translatable(TEXT + "no_changes"), width / 2, listTop + 7, InputControlsScreen.MUTED);
        graphics.disableScissor();
        super.render(graphics, mouseX, mouseY, delta);
        if (!tooltip.isEmpty()) graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
    }

    private static Component label(BindingValue value) {
        return value == null ? Component.translatable(TEXT + "inherit") : ControlCatalog.keyText(value);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        int max = Math.max(0, export.changes().size() * ROW - (height - 44 - listTop));
        scroll = Math.max(0, Math.min(max, scroll - (int) Math.round(delta * ROW * 2)));
        return true;
    }
}
