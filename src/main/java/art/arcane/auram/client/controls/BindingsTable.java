package art.arcane.auram.client.controls;

import art.arcane.auram.client.scroll.SmoothScrolling;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;

import static art.arcane.auram.client.controls.InputControlsScreen.*;

final class BindingsTable {
    private static final int TOP = 55;
    private static final int FILTER_Y = 28;
    private static final int ROW_HEIGHT = 22;
    private static final int GROUP_WIDTH = 103;

    enum Filter {
        ALL, CONFLICTS, BOUND, UNBOUND;

        boolean includes(ControlCatalog.Action action) {
            return switch (this) {
                case ALL -> true;
                case CONFLICTS -> !action.conflicts().isEmpty();
                case BOUND -> action.binding().bound();
                case UNBOUND -> !action.binding().bound();
            };
        }
    }

    private record Row(String heading, ControlCatalog.Action action) {}

    private final InputControlsScreen screen;
    private final ControlCatalog catalog;
    private final ClientControls controls;
    private EditBox search;
    private String query = "";
    private boolean groupByKey;
    private Filter filter = Filter.ALL;
    private int scroll;
    private double scrollPosition;
    private double scrollTarget;
    private long revision = -1;
    private List<Row> rows = List.of();

    BindingsTable(InputControlsScreen screen, ControlCatalog catalog, ClientControls controls) {
        this.screen = screen;
        this.catalog = catalog;
        this.controls = controls;
    }

    EditBox init(EditBox widget) {
        search = widget;
        search.setMaxLength(128);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            invalidate();
        });
        return search;
    }

    void visible(boolean active) {
        search.visible = active;
        search.active = active;
        if (!active) search.setFocused(false);
    }

    boolean editingText() { return search != null && search.visible && search.isFocused(); }
    void tick() { search.tick(); }

    List<Component> render(GuiGraphics graphics, Font font, int mouseX, int mouseY, String capture) {
        if (capture == null) {
            Component grouping = Component.translatable(TEXT + (groupByKey ? "group.key" : "group.mod"));
            screen.paintButton(graphics, 10, FILTER_Y, GROUP_WIDTH, 19, grouping, true, mouseX >= 10 && mouseX < GROUP_WIDTH + 10 && mouseY >= FILTER_Y && mouseY < FILTER_Y + 19);
            for (var choice : Filter.values()) {
                var rect = filterButton(choice);
                screen.paintButton(graphics, rect.x(), rect.y(), rect.w(), rect.h(),
                        Component.translatable(TEXT + "filter." + choice.name().toLowerCase(Locale.ROOT)),
                        filter == choice, rect.contains(mouseX, mouseY));
            }
        } else {
            graphics.drawString(font, Component.translatable(TEXT + "capture_help"), 10, FILTER_Y + 5, ACCENT);
        }
        graphics.fill(0, TOP - 1, screen.width, TOP, 0xff37505a);
        List<Component> tooltip = List.of();
        int bottom = screen.height - 4;
        var displayed = rows();
        if (capture == null) scrollPosition = SmoothScrolling.advance(scrollPosition, scrollTarget, 0.65);
        scroll = (int) Math.round(scrollPosition);
        graphics.enableScissor(0, TOP, screen.width, bottom);
        if (displayed.isEmpty()) graphics.drawString(font, Component.translatable(TEXT + "no_results"), 10, TOP + 7, MUTED);
        for (int i = scroll / ROW_HEIGHT; i < displayed.size(); i++) {
            int y = TOP + i * ROW_HEIGHT - scroll;
            if (y >= bottom) break;
            var row = displayed.get(i);
            var action = row.action();
            if (action == null) {
                graphics.fill(0, y, screen.width, y + ROW_HEIGHT - 1, 0xff19313b);
                graphics.drawString(font, font.plainSubstrByWidth(row.heading(), screen.width - 20), 10, y + 7, ACCENT);
            } else {
                boolean hovered = capture == null && mouseX >= 0 && mouseX < screen.width
                        && mouseY >= Math.max(TOP, y) && mouseY < Math.min(bottom, y + ROW_HEIGHT);
                boolean capturing = action.id().equals(capture);
                if (hovered || capturing) graphics.fill(0, y, screen.width, y + ROW_HEIGHT - 1, ACCENT_FILL);
                int color = action.conflicts().isEmpty() ? TEXT_COLOR : CONFLICT;
                int clearX = screen.width - 62;
                int bindingX = clearX - Math.min(147, screen.width / 3);
                String label = font.plainSubstrByWidth(action.label().getString(), bindingX - 20);
                graphics.drawString(font, label, 14, y + 7, color);
                Component chord = capturing ? Component.translatable(TEXT + "listening") : ControlCatalog.keyText(action.binding());
                screen.paintButton(graphics, bindingX, y + 1, clearX - bindingX - 3, ROW_HEIGHT - 3,
                        chord, capturing, hovered && mouseX >= bindingX && mouseX < clearX);
                if (action.effective().source() == ControlLayers.Source.PLAYER) {
                    screen.paintButton(graphics, clearX, y + 1, 57, ROW_HEIGHT - 3,
                            Component.translatable(TEXT + "clear"), false, hovered && mouseX >= clearX);
                }
                if (hovered) tooltip = InputControlsScreen.actionTooltip(action);
            }
        }
        graphics.disableScissor();
        int space = bottom - TOP;
        int total = displayed.size() * ROW_HEIGHT;
        if (total > space) {
            int length = Math.max(10, space * space / total);
            int offset = (space - length) * scroll / (total - space);
            graphics.fill(screen.width - 3, TOP + offset, screen.width - 1, TOP + offset + length, 0xff537781);
        }
        return tooltip;
    }

    boolean click(double x, double y) {
        if (y >= FILTER_Y && y < FILTER_Y + 19) {
            if (x >= 10 && x < GROUP_WIDTH + 10) {
                groupByKey = !groupByKey;
                invalidate();
                return true;
            }
            for (var choice : Filter.values()) {
                if (!filterButton(choice).contains(x, y)) continue;
                filter = choice;
                invalidate();
                return true;
            }
        }
        if (y < TOP || y >= screen.height - 4) return false;
        int index = (int) (y - TOP + scroll) / ROW_HEIGHT;
        var current = rows();
        if (index < current.size()) {
            var action = current.get(index).action();
            if (action != null) {
                if (x >= screen.width - 62 && action.effective().source() == ControlLayers.Source.PLAYER) controls.clear(action.id());
                else screen.startCapture(action.id());
            }
        }
        return true;
    }

    boolean scroll(double delta) {
        scrollTarget -= delta * ROW_HEIGHT * 2;
        clampScroll();
        return true;
    }

    private void invalidate() {
        revision = -1;
        scroll = 0;
        scrollPosition = scrollTarget = 0;
    }

    private void clampScroll() {
        int limit = Math.max(0, rows().size() * ROW_HEIGHT - (screen.height - 4 - TOP));
        scrollTarget = Math.max(0, Math.min(scrollTarget, limit));
        scrollPosition = Math.max(0, Math.min(scrollPosition, limit));
        scroll = (int) Math.round(scrollPosition);
    }

    private List<Row> rows() {
        long updated = controls.revision();
        if (revision != updated) {
            revision = updated;
            var groups = new TreeMap<String, List<ControlCatalog.Action>>(String.CASE_INSENSITIVE_ORDER);
            for (var action : catalog.actions()) {
                if (!filter.includes(action) || !action.matches(query)) continue;
                String name = groupByKey ? ControlCatalog.keyText(new BindingValue(action.binding().key(), BindingValue.Modifier.NONE)).getString()
                        : action.mod();
                groups.computeIfAbsent(name, ignored -> new ArrayList<>()).add(action);
            }
            var result = new ArrayList<Row>();
            groups.forEach((name, actions) -> {
                result.add(new Row(name, null));
                actions.forEach(action -> result.add(new Row(null, action)));
            });
            rows = result;
            clampScroll();
        }
        return rows;
    }

    private Rect filterButton(Filter filter) {
        int w = Math.min(70, (screen.width - 133) / Filter.values().length);
        return new Rect(122 + filter.ordinal() * w, FILTER_Y, w, 19);
    }
}
