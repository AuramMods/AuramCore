package art.arcane.auram.client.creative;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.CreativeModeTabRegistry;
import net.minecraftforge.fml.ModList;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class CreativeSidebar {
    static Supplier<String> jeiText = () -> "";
    static Supplier<? extends Collection<ItemStack>> jeiResults = List::of;
    static long jeiRevision;

    private static Runnable unfocusJei = () -> {};

    public static void bindJei(Supplier<String> text, Supplier<? extends Collection<ItemStack>> results,
                               Runnable unfocus) {
        unfocusJei = unfocus;
        jeiText = text;
        jeiResults = results;
        jeiRevision++;
    }

    public static void jeiChanged() { jeiRevision++; }

    private static final int MARGIN = 4;
    private static final int CELL = 18;
    private final CreativeModeInventoryScreen screen;
    private final Supplier<CreativeModeTab> selected;
    private final Supplier<String> creativeText;
    private final Consumer<CreativeModeTab> select;
    private final EditBox search;
    private CreativeTabFilter catalog;
    private List<CreativeTabFilter.Entry> visible = List.of();
    private Button darkMode;
    private boolean bookmarks;
    private int columns, rows, page, pages, right;
    private boolean captured;
    private int capturedButton;
    private CreativeModeTab previousTab;
    private int panelClearance;

    public CreativeSidebar(CreativeModeInventoryScreen screen, Supplier<CreativeModeTab> selected,
                           Supplier<String> creativeText, Consumer<CreativeModeTab> select) {
        this.screen = screen;
        this.selected = selected;
        this.creativeText = creativeText;
        this.select = select;
        Component label = Component.translatable("auram.creative.find_tabs");
        search = new EditBox(Minecraft.getInstance().font, MARGIN, 0, 20, 20, label);
        search.setHint(label.copy().withStyle(ChatFormatting.GRAY));
        resetTabs();
    }

    public void resetTabs() { catalog = new CreativeTabFilter(); }
    public void creativeChanged() { catalog.creativeChanged(); }
    public boolean bookmarks() { return bookmarks; }
    public void bookmarks(boolean on) {
        bookmarks = on;
        search.setFocused(false);
    }

    public void darkMode(Button button) {
        darkMode = button;
        positionControls();
    }

    public int controlsX() { return screen.getGuiLeft() + 6; }
    public int controlsY() {
        int top = screen.getGuiTop();
        return top >= 22 ? top - 22 : Math.min(screen.height - 20, top + screen.getYSize() + 2);
    }

    private void positionControls() {
        if (darkMode != null) {
            darkMode.setX(controlsX() + 44);
            darkMode.setY(controlsY());
        }
    }

    public boolean overControls(double x, double y) {
        return x >= controlsX() && x < controlsX() + (darkMode == null ? 42 : 44 + darkMode.getWidth())
            && y >= controlsY() && y < controlsY() + 20;
    }

    private void layout() {
        var tab = selected.get();
        if (previousTab != tab) {
            previousTab = tab;
            panelClearance = FancyPanel.clearance(tab);
        }
        right = screen.getGuiLeft() - MARGIN - panelClearance;
        columns = Math.max(1, (right - MARGIN) / CELL);
        int gridWidth = Math.max(1, right - MARGIN);
        search.setWidth(gridWidth);
        search.setY(screen.height - MARGIN - 20);
        var filtered = catalog.filter(search.getValue(),
            tab.getType() == CreativeModeTab.Type.SEARCH && !creativeText.get().isEmpty(), screen.getMenu().items);
        if (filtered != visible) page = 0;
        visible = filtered;
        int height = search.getY() - 2 - MARGIN;
        rows = Math.max(1, height / CELL);
        if (visible.size() > columns * rows) rows = Math.max(1, (height - CELL) / CELL);
        pages = Math.max(1, (visible.size() + columns * rows - 1) / (columns * rows));
        page = Math.min(page, pages - 1);
    }

    private int gridTop() { return MARGIN + (pages > 1 ? CELL : 0); }
    private int cell(double x, double y) {
        if (x < MARGIN || x >= MARGIN + columns * CELL || y < gridTop() || y >= gridTop() + rows * CELL) return -1;
        int i = page * columns * rows + ((int)y - gridTop()) / CELL * columns + ((int)x - MARGIN) / CELL;
        return i < visible.size() ? i : -1;
    }

    public void render(GuiGraphics graphics, int mx, int my, float tick) {
        positionControls();
        if (bookmarks) return;
        layout();
        var font = Minecraft.getInstance().font;
        if (pages > 1) {
            graphics.drawString(font, "<", MARGIN + 2, MARGIN + 4, page > 0 ? -1 : 0xff808080);
            graphics.drawString(font, ">", right - 8, MARGIN + 4, page + 1 < pages ? -1 : 0xff808080);
            String label = (page + 1) + "/" + pages;
            if (font.width(label) + 18 <= right - MARGIN)
                graphics.drawCenteredString(font, label, (MARGIN + right) / 2, MARGIN + 4, -1);
        }
        int hovered = cell(mx, my), first = page * columns * rows;
        for (int i = first; i < Math.min(visible.size(), first + rows * columns); i++) {
            var tab = visible.get(i).tab();
            int x = MARGIN + (i - first) % columns * CELL, y = gridTop() + (i - first) / columns * CELL;
            if (i == hovered) graphics.fill(x, y, x + CELL, y + CELL, 0x55ffffff);
            if (tab == selected.get()) graphics.renderOutline(x, y, CELL, CELL, 0xbbffffff);
            graphics.renderItem(tab.getIconItem(), x + 1, y + 1);
        }
        search.render(graphics, mx, my, tick);
        if (hovered >= 0) {
            var entry = visible.get(hovered);
            graphics.renderComponentTooltip(font, List.of(entry.tab().getDisplayName(),
                Component.literal(entry.owner()).withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC)), mx, my);
        }
    }

    public boolean overGrid(double x, double y) {
        return !bookmarks && x >= MARGIN && x < right && y >= MARGIN && y < screen.height - MARGIN;
    }

    public boolean click(double x, double y, int button) {
        if (!bookmarks) layout();
        boolean field = !bookmarks && search.isMouseOver(x, y);
        search.setFocused(field);
        if (!overGrid(x, y)) return false;
        unfocusJei.run();
        captured = true;
        capturedButton = button;
        if (field) {
            if (button == 1) search.setValue("");
            else search.mouseClicked(x, y, button);
        } else if (button == 0) {
            if (pages > 1 && y < gridTop()) {
                if (x < MARGIN + 14) page = Math.max(0, page - 1);
                else if (x >= right - 14) page = Math.min(pages - 1, page + 1);
            } else {
                int i = cell(x, y);
                if (i >= 0) select.accept(visible.get(i).tab());
            }
        }
        return true;
    }

    public boolean release(int button) {
        if (!captured || capturedButton != button) return false;
        captured = false;
        return true;
    }

    public boolean scroll(double x, double y, double delta) {
        if (!overGrid(x, y)) return false;
        page = Math.max(0, Math.min(pages - 1, page - (int)Math.signum(delta)));
        return true;
    }

    public EditBox search() { return search; }

    private static final class FancyPanel {
        private static final Map<?, ?> SECTIONS = sections();

        private static Map<?, ?> sections() {
            if (!ModList.get().isLoaded("fancytabsections")) return Map.of();
            try {
                var mod = Class.forName("net.mcexpanded.fancytabsections.FancyTabSections");
                return (Map<?, ?>) mod.getField("REGISTERED_TABS").get(null);
            } catch (ReflectiveOperationException ignored) {
                return Map.of();
            }
        }

        static int clearance(CreativeModeTab tab) {
            Object entries = SECTIONS.get(CreativeModeTabRegistry.getName(tab));
            return entries instanceof List<?> sections && !sections.isEmpty() ? 26 : 0;
        }
    }
}
