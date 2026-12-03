package art.arcane.auram.map.client;

import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftblibrary.ui.BaseScreen;
import dev.ftb.mods.ftblibrary.ui.Button;
import dev.ftb.mods.ftblibrary.ui.ContextMenu;
import dev.ftb.mods.ftblibrary.ui.ContextMenuItem;
import dev.ftb.mods.ftblibrary.ui.Theme;
import dev.ftb.mods.ftblibrary.ui.WidgetType;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

public final class FtbDimensionMenu extends ContextMenu {
    private static final int MARGIN = 3;
    private static final int ROW_HEIGHT = 14;

    private final Button globe;
    private final int selectedRow;

    public FtbDimensionMenu(BaseScreen screen, Button globe, List<MapDimension> dimensions, MapDimension selected,
                            Consumer<MapDimension> select) {
        super(screen, dimensions.stream().<ContextMenuItem>map(dimension ->
                new DimensionItem(dimension, dimension == selected, select)).toList());
        this.globe = globe;
        selectedRow = dimensions.indexOf(selected);
        setDrawVerticalSeparators(false);
        setOnlyRenderWidgetsInside(true);
        setScrollStep(ROW_HEIGHT * 3);
    }

    @Override
    public void alignWidgets() {
        int availableHeight = Math.max(ROW_HEIGHT + MARGIN * 2, globe.getPosY() - MARGIN * 2);
        int rowCount = Math.min(widgets.size(), (availableHeight - MARGIN * 2) / ROW_HEIGHT);
        int rowWidth = Math.min(getGui().width - 10 - MARGIN * 3,
                widgets.stream().mapToInt(widget -> widget.width).max().orElse(0));
        setSize(rowWidth + MARGIN * 2, rowCount * ROW_HEIGHT + MARGIN * 2);
        int top = Math.max(MARGIN, globe.getPosY() - height - MARGIN);
        setPos(MARGIN, top);
        for (int row = 0; row < widgets.size(); row++) {
            widgets.get(row).setPosAndSize(MARGIN, MARGIN + row * ROW_HEIGHT, rowWidth, ROW_HEIGHT);
        }
        setScrollY(Math.max(0, selectedRow - rowCount + 1) * ROW_HEIGHT);
    }

    @Override
    public int getContentHeight() {
        return widgets.size() * ROW_HEIGHT + MARGIN * 2;
    }

    private static final class DimensionItem extends ContextMenuItem {
        private final String dimensionId;
        private final boolean selected;

        private DimensionItem(MapDimension dimension, boolean selected, Consumer<MapDimension> select) {
            super(Component.literal(label(dimension)), Icons.CHECK, button -> select.accept(dimension));
            dimensionId = dimension.dimension.location().toString();
            this.selected = selected;
        }

        private static String label(MapDimension dimension) {
            var id = dimension.dimension.location();
            String path = id.getPath().replace('_', ' ');
            return id.getNamespace().equals("minecraft") ? path : id.getNamespace() + ": " + path;
        }

        @Override
        public void drawIcon(GuiGraphics graphics, Theme theme, int x, int y, int width, int height) {
            theme.drawCheckboxBackground(graphics, x, y, width, height, false);
            theme.drawCheckbox(graphics, x + 1, y + 1, width - 2, height - 2, WidgetType.NORMAL, selected, false);
        }

        @Override
        public void addMouseOverText(TooltipList tooltip) {
            tooltip.add(Component.literal(dimensionId));
        }
    }
}
