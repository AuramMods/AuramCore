package art.arcane.auram.client.settings;

import art.arcane.auram.client.scroll.SmoothScrolling;
import art.arcane.auram.mixin.controls.SliderValueAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

public final class SettingsList extends AbstractContainerEventHandler implements NarratableEntry {
    private static final int TOP = SettingsTabs.HEIGHT + 3;
    private static final int ROW_HEIGHT = 27;
    private static final int INSET = 14;
    private static final int GAP = 4;
    private static final double SMOOTHNESS = 0.65;

    private final Minecraft client;
    private final EditBox search;
    private final int width;
    private final int bottom;
    private final int controlWidth;
    private final List<Row> rows;
    private final Map<Row, List<AbstractWidget>> controls = new IdentityHashMap<>();
    private List<Row> filtered = List.of();
    private List<VisibleRow> visibleRows = List.of();
    private List<AbstractWidget> widgets = List.of();
    private boolean active;
    private double scroll;
    private double target;
    private double scrollbarGrab = -1;

    public record Row(Component name, String searchText, Supplier<List<AbstractWidget>> controls,
                      Supplier<List<Component>> tooltip) {
        public Row {
            searchText = searchText.toLowerCase(Locale.ROOT);
        }
    }

    private record VisibleRow(Row row, int y, List<AbstractWidget> controls) {}

    public SettingsList(Minecraft client, SettingsTabs tabs, int width, int bottom, List<Row> rows,
                        Component hint, String query) {
        this.client = client;
        this.width = width;
        this.bottom = Math.max(TOP + ROW_HEIGHT, bottom);
        this.controlWidth = Math.min(184, width / 2 - 18);
        this.rows = List.copyOf(rows);
        search = tabs.search(client.font, width, hint);
        search.setMaxLength(128);
        search.setValue(query);
        search.setResponder(this::filter);
        filter(query);
    }

    public static Row nativeOption(Minecraft client, OptionInstance<?> option) {
        var label = Component.literal(option.toString());
        return new Row(label, label.getString(),
                () -> List.of(option.createButton(client.options, 0, 0, 40)), List::of);
    }

    public String query() { return search.getValue(); }
    public void tick() { search.tick(); }

    public void active(boolean active) {
        this.active = active;
        search.visible = active;
        search.active = active;
        if (!active) {
            setFocused(null);
            setDragging(false);
            scrollbarGrab = -1;
        }
    }

    private void filter(String query) {
        var words = query.toLowerCase(Locale.ROOT).strip().split("\\s+");
        filtered = rows.stream().filter(row -> matches(row.searchText(), words)).toList();
        setFocused(getFocused() == search ? search : null);
        scroll = target = 0;
        layout();
    }

    static boolean matches(String searchText, String[] words) {
        for (String word : words) if (!searchText.contains(word)) return false;
        return true;
    }

    private void layout() {
        int offset = (int) Math.round(scroll);
        var visible = new ArrayList<VisibleRow>();
        var nearby = new ArrayList<AbstractWidget>();
        for (int index = offset / ROW_HEIGHT; index < filtered.size(); index++) {
            int y = TOP + index * ROW_HEIGHT - offset;
            if (y >= bottom) break;
            Row row = filtered.get(index);
            List<AbstractWidget> rowControls = controls.computeIfAbsent(row, item -> item.controls().get());
            int x = width - INSET - controlWidth;
            for (var widget : rowControls) {
                int w = widget == rowControls.get(rowControls.size() - 1) ? width - INSET - x : widget.getWidth();
                widget.setX(x);
                widget.setY(y + 3);
                widget.setWidth(w);
                x += w + GAP;
                nearby.add(widget);
            }
            visible.add(new VisibleRow(row, y, rowControls));
        }
        visibleRows = visible;
        widgets = nearby;
        if (!isDragging() && getFocused() != search && !widgets.contains(getFocused())) setFocused(null);
    }

    // Only visible tiles own interactive widgets.
    List<AbstractWidget> widgets() { return widgets; }

    @Override
    public List<? extends GuiEventListener> children() {
        if (!active) return List.of();
        var children = new ArrayList<AbstractWidget>(widgets.size() + 1);
        children.add(search);
        children.addAll(widgets);
        return children;
    }

    @Override
    public NarrationPriority narrationPriority() {
        return getFocused() instanceof AbstractWidget widget ? widget.narrationPriority() : NarrationPriority.NONE;
    }

    @Override
    public void updateNarration(NarrationElementOutput output) {
        if (getFocused() instanceof AbstractWidget widget) widget.updateNarration(output);
    }

    @Override
    public boolean isActive() { return active; }

    @Override
    public boolean isMouseOver(double x, double y) {
        return active && (search.isMouseOver(x, y) || x >= 0 && x < width && y >= TOP && y < bottom);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (!isMouseOver(x, y)) return false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && x >= width - 8 && y >= TOP && scrollLimit() > 0) {
            scrollbarGrab = Mth.clamp(y - thumbTop(), 0, thumbLength());
            dragThumb(y);
            setDragging(true);
            return true;
        }
        if (super.mouseClicked(x, y, button)) return true;
        setFocused(null);
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (scrollbarGrab < 0) return super.mouseDragged(x, y, button, dx, dy);
        dragThumb(y);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (scrollbarGrab >= 0) {
            scrollbarGrab = -1;
            setDragging(false);
            return true;
        }
        GuiEventListener focused = getFocused();
        setDragging(false);
        return focused != null && focused.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (!active || y < TOP || y >= bottom) return false;
        if (!isDragging()) target = Mth.clamp(target - delta * ROW_HEIGHT * 1.5, 0, scrollLimit());
        return true;
    }

    private int scrollLimit() { return Math.max(0, filtered.size() * ROW_HEIGHT - (bottom - TOP)); }
    private int thumbLength() {
        int space = bottom - TOP;
        return Math.max(12, (int) ((long) space * space / (filtered.size() * ROW_HEIGHT)));
    }
    private int thumbTop() {
        return TOP + (int) Math.round((bottom - TOP - thumbLength()) * scroll / scrollLimit());
    }
    private void dragThumb(double y) {
        target = scroll = scrollLimit() * Mth.clamp((y - TOP - scrollbarGrab) / (bottom - TOP - thumbLength()), 0, 1);
        layout();
    }

    public List<FormattedCharSequence> render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        search.render(graphics, mouseX, mouseY, partialTick);
        double previous = scroll;
        if (!isDragging()) scroll = SmoothScrolling.advance(scroll, target, SMOOTHNESS);
        if ((int) Math.round(previous) != (int) Math.round(scroll)) layout();
        var tooltip = new ArrayList<FormattedCharSequence>();
        var font = client.font;
        graphics.enableScissor(0, TOP, width, bottom);
        try {
            if (visibleRows.isEmpty()) graphics.drawString(font, Component.translatable("gui.auram.settings.no_results"),
                    INSET, TOP + 8, SettingsTabs.MUTED);
            for (var tile : visibleRows) {
                int y = tile.y();
                boolean hovered = mouseX >= 0 && mouseX < width - 8 && mouseY >= Math.max(y, TOP)
                        && mouseY < Math.min(bottom, y + ROW_HEIGHT);
                if (hovered) graphics.fill(0, y, width - 9, y + ROW_HEIGHT - 1, 0x5024404b);
                graphics.fill(0, y + ROW_HEIGHT - 1, width, y + ROW_HEIGHT, 0xff29404a);
                String label = tile.row().name().getString();
                int labelWidth = width - controlWidth - 2 * INSET - 9;
                graphics.drawString(font, font.plainSubstrByWidth(label, labelWidth), INSET, y + 9, SettingsTabs.TEXT);
                if (hovered) {
                    var details = tile.row().tooltip().get();
                    if (details.isEmpty() && font.width(label) > labelWidth) details = List.of(tile.row().name());
                    for (Component line : details) tooltip.addAll(font.split(line, Math.min(280, width - 24)));
                }
                for (var widget : tile.controls()) {
                    boolean hover = hovered && widget.isMouseOver(mouseX, mouseY);
                    paintControl(graphics, widget, hover);
                    if (hover && widget.getTooltip() != null) tooltip.addAll(widget.getTooltip().toCharSequence(client));
                }
            }
        } finally {
            graphics.disableScissor();
        }
        if (scrollLimit() > 0) {
            int y = thumbTop();
            graphics.fill(width - 6, TOP, width - 2, bottom, 0xff142630);
            graphics.fill(width - 6, y, width - 2, y + thumbLength(), scrollbarGrab >= 0 ? SettingsTabs.ACCENT : 0xff537781);
        }
        return tooltip;
    }

    private void paintControl(GuiGraphics graphics, AbstractWidget widget, boolean hover) {
        int x = widget.getX();
        int y = widget.getY();
        int w = widget.getWidth();
        boolean highlight = hover || widget.isFocused();
        boolean slider = widget instanceof AbstractSliderButton;
        graphics.fill(x, y, x + w, y + 20, highlight ? SettingsTabs.SELECTED : 0xff172b35);
        if (slider) {
            double position = ((SliderValueAccess) widget).auram$position();
            int thumb = x + 3 + (int) Math.round((w - 7) * position);
            graphics.fill(x + 3, y + 15, x + w - 3, y + 17, 0xff345660);
            graphics.fill(x + 3, y + 15, thumb, y + 17, 0xff6aabb7);
            graphics.fill(thumb - 2, y + 12, thumb + 2, y + 19, highlight ? SettingsTabs.ACCENT : 0xff76b8c0);
        }
        var value = formattedValue(widget.getMessage());
        var font = client.font;
        var text = Language.getInstance().getVisualOrder(font.substrByWidth(value, Math.max(1, w - 6)));
        graphics.drawCenteredString(font, text, x + w / 2, y + (slider ? 2 : 6),
                widget.active ? SettingsTabs.TEXT : SettingsTabs.MUTED);
        if (highlight) graphics.renderOutline(x, y, w, 20, 0xff638a95);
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
