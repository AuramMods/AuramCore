package art.arcane.auram.client.menu;

import art.arcane.auram.books.BookLibraryNetwork;
import art.arcane.auram.books.CarriedBooks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class BooksScreen extends Screen {
    private static final int TILE_HEIGHT = 26;
    private static final int TILE_GAP = 4;
    private static final int TILE_TEXT_INSET = 25;
    private static final int TILE_END_PADDING = 7;
    private static final int GRID_TOP = AuramMenu.BAR_HEIGHT + 40;
    private static final int GRID_LEFT = 55;
    private static final int GRID_RIGHT_INSET = 15;
    private static final int BOTTOM_INSET = 10;
    private static final int DOCK_TOP = AuramMenu.BAR_HEIGHT + 7;
    private static final int DOCK_LEFT = 11;
    private static final int DOCK_WIDTH = 34;
    private static final int DOCK_GAP = 2;
    private static final int TEXT = 0xffe2e9f2;
    private static final int SUBTLE_TEXT = 0xffa2b7cb;
    private static final Style BOOK_FONT = Style.EMPTY.withFont(new ResourceLocation("minecraft", "uniform"));
    private static final Component PIN_HINT = Component.translatable("gui.auram.menu.books_pin_hint");
    private static final Component UNPIN_HINT = Component.translatable("gui.auram.menu.books_unpin_hint")
            .withStyle(Style.EMPTY.withColor(0xa2b7cb));
    private static final FormattedText ELLIPSIS = Component.literal("…").withStyle(BOOK_FONT);
    private static BookPreferences library;

    private final BookPreferences preferences;
    private final BooksReopenShortcut reopen = new BooksReopenShortcut();
    private Map<String, ItemStack> books = Map.of();
    private List<BookTile> tiles = List.of();
    private EditBox search;
    private Press press;
    private boolean dragging;
    private double scroll;
    private double targetScroll;
    private long lastFrame;
    private int refreshTicks;
    private boolean libraryChanged;
    private int openingKey;
    private int openingScancode;
    private int openingCharacter;

    BooksScreen() {
        super(Component.translatable("gui.auram.menu.books"));
        if (library == null) library = new BookPreferences(FMLPaths.CONFIGDIR.get().resolve("auram-books.json"));
        preferences = library;
    }

    @Override
    protected void init() {
        String query = search == null ? "" : search.getValue();
        int searchWidth = Math.min(260, gridWidth());
        search = new EditBox(font, GRID_LEFT, AuramMenu.BAR_HEIGHT + 9, searchWidth, 22,
                Component.translatable("gui.auram.menu.books_search"));
        search.setMaxLength(96);
        search.setHint(Component.translatable("gui.auram.menu.books_search"));
        search.setTextColor(TEXT);
        search.setValue(query);
        search.setResponder(ignored -> {
            scroll = targetScroll = 0;
            filter();
        });
        addRenderableWidget(search);
        setInitialFocus(search);
        if (minecraft.player != null && BookLibraryClient.available(minecraft.player)) BookLibraryNetwork.requestList();
        refresh();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        search.tick();
        if (libraryChanged || ++refreshTicks >= 10) {
            libraryChanged = false;
            refreshTicks = 0;
            refresh();
        }
    }

    void libraryChanged() {
        libraryChanged = true;
    }

    void openedByKey(int key, int scanCode) {
        reopen.start(System.nanoTime());
        openingKey = key;
        openingScancode = scanCode;
        String name = GLFW.glfwGetKeyName(key, scanCode);
        openingCharacter = name != null && name.length() == 1 ? Character.toLowerCase(name.charAt(0)) : 0;
    }

    boolean handleReopenKey() {
        if (reopen.held()) return true;
        String last = preferences.lastOpened();
        var book = last == null ? null : entry(last);
        if (book == null || !reopen.inWindow(System.nanoTime()) || !search.getValue().isBlank()) {
            setFocused(search);
            return false;
        }
        reopen.consume();
        open(book);
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scanCode, int modifiers) {
        if (key == openingKey && scanCode == openingScancode) reopen.release();
        return super.keyReleased(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (reopen.held() && Character.toLowerCase(c) == openingCharacter) return true;
        return super.charTyped(c, modifiers);
    }

    boolean editingText() {
        return search.isFocused();
    }

    boolean useKey(int key, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (!tiles.isEmpty()) open(tiles.get(0).entry());
            return true;
        }
        if (modifiers != 0) return false;
        int slot = key >= GLFW.GLFW_KEY_KP_1 && key <= GLFW.GLFW_KEY_KP_9
                ? key - GLFW.GLFW_KEY_KP_1 : key - GLFW.GLFW_KEY_1;
        if (slot < 0 || slot >= BookPreferences.DOCK_SIZE) return false;
        var pinned = dockBook(slot);
        if (pinned == null) return false;
        open(pinned);
        return true;
    }

    private void refresh() {
        if (minecraft.player == null) return;
        if (BookLibraryClient.available(minecraft.player)) {
            books = BookLibraryClient.books();
        } else {
            var current = new HashMap<String, ItemStack>();
            CarriedBooks.list(minecraft.player).forEach((key, book) -> current.put(key, book.stack()));
            books = current;
        }
        filter();
    }

    private void filter() {
        String[] terms = search.getValue().strip().toLowerCase(Locale.ROOT).split("\\s+");
        Map<String, Integer> ranks = new HashMap<>();
        var history = preferences.recent();
        for (int index = 0; index < history.size(); index++) ranks.put(history.get(index), index);
        List<BookTile> updated = new ArrayList<>();
        String last = preferences.lastOpened();
        Component shortcut = AuramMenu.booksKeyLabel();
        int tileLabelWidth = tileWidth() - TILE_TEXT_INSET - TILE_END_PADDING;
        int ellipsisWidth = font.width(ELLIPSIS);
        for (var book : books.entrySet()) {
            var entry = new Entry(book.getKey(), book.getValue());
            String name = entry.stack().getHoverName().getString();
            String searchable = (name + " " + ForgeRegistries.ITEMS.getKey(entry.stack().getItem())).toLowerCase(Locale.ROOT);
            boolean matches = true;
            for (String term : terms) {
                if (!searchable.contains(term)) {
                    matches = false;
                    break;
                }
            }
            if (matches) {
                Component badge = entry.key().equals(last) ? shortcut : null;
                int badgeWidth = badge == null ? 0 : font.width(badge) + 14;
                int labelWidth = tileLabelWidth - badgeWidth;
                var label = Component.literal(name).withStyle(BOOK_FONT);
                FormattedText clipped = font.width(label) <= labelWidth ? label : FormattedText.composite(
                        font.substrByWidth(label, Math.max(0, labelWidth - ellipsisWidth)), ELLIPSIS);
                updated.add(new BookTile(entry, name, Language.getInstance().getVisualOrder(clipped), badge));
            }
        }
        updated.sort(Comparator.comparingInt((BookTile tile) -> ranks.getOrDefault(tile.entry().key(), Integer.MAX_VALUE))
                .thenComparing(BookTile::name, String.CASE_INSENSITIVE_ORDER));
        tiles = updated;
        targetScroll = Math.min(targetScroll, maximumScroll());
        scroll = Math.min(scroll, maximumScroll());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        stepScroll();
        int viewportBottom = gridBottom();
        if (viewportBottom > GRID_TOP) {
            graphics.enableScissor(GRID_LEFT, GRID_TOP, width - GRID_RIGHT_INSET, viewportBottom);
            int rowStride = TILE_HEIGHT + TILE_GAP;
            int offset = (int) scroll;
            int columns = columnCount();
            int tileWidth = tileWidth();
            int start = offset / rowStride * columns;
            boolean shortcutActive = search.getValue().isBlank() && reopen.inWindow(System.nanoTime());
            for (int index = start; index < tiles.size(); index++) {
                int x = GRID_LEFT + index % columns * (tileWidth + TILE_GAP);
                int y = GRID_TOP + index / columns * rowStride - offset;
                if (y >= viewportBottom) break;
                renderTile(graphics, tiles.get(index), x, y, tileWidth, shortcutActive,
                        mouseY >= GRID_TOP && mouseY < viewportBottom
                                && contains(mouseX, mouseY, x, y, tileWidth, TILE_HEIGHT));
            }
            graphics.disableScissor();
            if (tiles.isEmpty()) {
                String message = books.isEmpty() ? "books_empty" : "books_no_results";
                graphics.drawCenteredString(font, Component.translatable("gui.auram.menu." + message),
                        GRID_LEFT + gridWidth() / 2, (GRID_TOP + viewportBottom) / 2, SUBTLE_TEXT);
            }
        }
        drawScrollbar(graphics);
        drawDock(graphics, mouseX, mouseY);
        super.render(graphics, mouseX, mouseY, partialTick);

        if (dragging && press != null) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 400);
            drawItem(graphics, press.entry().stack(), mouseX, mouseY, 1);
            graphics.pose().popPose();
        } else if (contains(mouseX, mouseY, DOCK_LEFT - 4, DOCK_TOP - 4, DOCK_WIDTH + 8, dockHeight() + 8)) {
            int slot = dockIndex(mouseX, mouseY);
            var pinned = slot < 0 ? null : dockBook(slot);
            var tooltip = pinned == null ? List.of(PIN_HINT, UNPIN_HINT)
                    : List.of(pinned.stack().getHoverName(), PIN_HINT, UNPIN_HINT);
            graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
        } else {
            var hovered = tileAt(mouseX, mouseY);
            if (hovered != null && hovered.shortcut() != null) {
                graphics.renderComponentTooltip(font, List.of(hovered.entry().stack().getHoverName(),
                        Component.translatable("gui.auram.menu.books_reopen_hint", hovered.shortcut())), mouseX, mouseY);
            } else if (hovered != null) {
                graphics.renderTooltip(font, hovered.entry().stack(), mouseX, mouseY);
            }
        }
    }

    private void stepScroll() {
        long now = System.nanoTime();
        if (lastFrame != 0) {
            double blend = -Math.expm1(-16 * ((now - lastFrame) * 1.0e-9));
            scroll += (targetScroll - scroll) * blend;
            if (Math.abs(targetScroll - scroll) < 0.25) scroll = targetScroll;
        }
        lastFrame = now;
    }

    private void renderTile(GuiGraphics graphics, BookTile tile, int x, int y, int w,
                            boolean shortcutActive, boolean hovered) {
        boolean recent = tile.shortcut() != null;
        if (hovered || recent) {
            graphics.fill(x, y, x + w, y + TILE_HEIGHT, hovered ? 0xbb294759 : 0x87203e51);
            graphics.fill(x, y + 3, x + 2, y + TILE_HEIGHT - 3, hovered || shortcutActive ? 0xff85e1d7 : 0xff568b96);
        }
        int textY = y + (TILE_HEIGHT - font.lineHeight) / 2;
        drawItem(graphics, tile.entry().stack(), x + 13, y + TILE_HEIGHT / 2, 0.875F);
        graphics.drawString(font, tile.label(), x + TILE_TEXT_INSET, textY, TEXT);
        if (recent) {
            int badgeWidth = font.width(tile.shortcut()) + 8;
            int badgeX = x + w - TILE_END_PADDING - badgeWidth;
            graphics.fill(badgeX, textY - 2, badgeX + badgeWidth, textY + font.lineHeight + 2,
                    shortcutActive ? 0xff375d69 : 0xff233b49);
            graphics.drawString(font, tile.shortcut(), badgeX + 4, textY, shortcutActive ? 0xffd1fff7 : SUBTLE_TEXT);
        }
    }

    private static void drawItem(GuiGraphics graphics, ItemStack item, int x, int y, float scale) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.renderItem(item, -8, -8);
        graphics.pose().popPose();
    }

    private void drawScrollbar(GuiGraphics graphics) {
        double overflow = maximumScroll();
        int viewport = gridBottom() - GRID_TOP;
        if (overflow == 0 || viewport <= 0) return;
        int thumb = Math.min(viewport, Math.max(12, (int) (viewport * viewport / (overflow + viewport))));
        int y = GRID_TOP + (int) (scroll / overflow * (viewport - thumb));
        graphics.fill(width - 8, GRID_TOP, width - 5, gridBottom(), 0x99101b2b);
        graphics.fill(width - 8, y, width - 5, y + thumb, 0xb269a6b8);
    }

    private void drawDock(GuiGraphics graphics, int mouseX, int mouseY) {
        int slotHeight = dockSlotHeight();
        int top = DOCK_TOP;
        graphics.fill(DOCK_LEFT - 4, top - 4, DOCK_LEFT + DOCK_WIDTH + 4, top + dockHeight() + 4, 0xc90c1825);
        for (int index = 0; index < BookPreferences.DOCK_SIZE; index++) {
            int y = top + index * (slotHeight + DOCK_GAP);
            boolean hovered = contains(mouseX, mouseY, DOCK_LEFT, y, DOCK_WIDTH, slotHeight);
            graphics.fill(DOCK_LEFT, y, DOCK_LEFT + DOCK_WIDTH, y + slotHeight, hovered ? 0xff284657 : 0xff172a3a);
            if (hovered) {
                graphics.renderOutline(DOCK_LEFT, y, DOCK_WIDTH, slotHeight, dragging ? 0xff85e1d7 : 0xff568b96);
            }
            var book = dockBook(index);
            if (book != null) {
                drawItem(graphics, book.stack(), DOCK_LEFT + 23, y + slotHeight / 2, Math.min(1, slotHeight / 16F));
            }
            graphics.drawString(font, Integer.toString(index + 1), DOCK_LEFT + 4,
                    y + (slotHeight - font.lineHeight) / 2, SUBTLE_TEXT);
        }
    }

    private int gridBottom() {
        return height - BOTTOM_INSET;
    }

    private int gridWidth() {
        return width - GRID_LEFT - GRID_RIGHT_INSET;
    }

    private int columnCount() {
        return gridWidth() >= 480 ? 3 : 2;
    }

    private int tileWidth() {
        int columns = columnCount();
        return (gridWidth() - (columns - 1) * TILE_GAP) / columns;
    }

    private double maximumScroll() {
        int columns = columnCount();
        int rows = (tiles.size() + columns - 1) / columns;
        return Math.max(0, rows * (TILE_HEIGHT + TILE_GAP) - TILE_GAP - Math.max(0, gridBottom() - GRID_TOP));
    }

    private int dockSlotHeight() {
        return Mth.clamp((gridBottom() - DOCK_TOP - (BookPreferences.DOCK_SIZE - 1) * DOCK_GAP)
                / BookPreferences.DOCK_SIZE, 1, 26);
    }

    private int dockHeight() {
        return BookPreferences.DOCK_SIZE * (dockSlotHeight() + DOCK_GAP) - DOCK_GAP;
    }

    private int dockIndex(double x, double y) {
        if (!contains(x, y, DOCK_LEFT, DOCK_TOP, DOCK_WIDTH, dockHeight())) return -1;
        int localY = (int) (y - DOCK_TOP);
        int stride = dockSlotHeight() + DOCK_GAP;
        return localY % stride < dockSlotHeight() ? localY / stride : -1;
    }

    private Entry dockBook(int slot) {
        String key = preferences.pinned(slot);
        return key == null ? null : entry(key);
    }

    private BookTile tileAt(double x, double y) {
        if (!contains(x, y, GRID_LEFT, GRID_TOP, gridWidth(), gridBottom() - GRID_TOP)) return null;
        int stride = tileWidth() + TILE_GAP;
        int localX = (int) (x - GRID_LEFT);
        int localY = (int) (y - GRID_TOP) + (int) scroll;
        int column = localX / stride;
        int row = localY / (TILE_HEIGHT + TILE_GAP);
        if (column >= columnCount() || localX % stride >= tileWidth()
                || localY % (TILE_HEIGHT + TILE_GAP) >= TILE_HEIGHT) return null;
        int index = row * columnCount() + column;
        return index < tiles.size() ? tiles.get(index) : null;
    }

    private Entry bookAt(double x, double y) {
        int dock = dockIndex(x, y);
        if (dock >= 0) return dockBook(dock);
        var tile = tileAt(x, y);
        return tile == null ? null : tile.entry();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (search.isMouseOver(x, y)) return super.mouseClicked(x, y, button);
        setFocused(null);
        int dock = dockIndex(x, y);
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && dock >= 0) {
            preferences.unpin(dock);
            return true;
        }
        var entry = bookAt(x, y);
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || entry == null) return false;
        press = new Press(entry, x, y);
        dragging = false;
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || press == null) return super.mouseDragged(x, y, button, dx, dy);
        dragging |= Math.hypot(x - press.x(), y - press.y()) >= 4;
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || press == null) return super.mouseReleased(x, y, button);
        var entry = press.entry();
        press = null;
        int slot = dockIndex(x, y);
        if (dragging) {
            if (slot >= 0 && books.containsKey(entry.key())) preferences.pin(slot, entry.key());
        } else {
            var released = bookAt(x, y);
            if (released != null && released.key().equals(entry.key())) open(entry);
        }
        dragging = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (!contains(x, y, GRID_LEFT, GRID_TOP, width - GRID_LEFT, gridBottom() - GRID_TOP)) return false;
        targetScroll = Mth.clamp(targetScroll - delta * 48, 0, maximumScroll());
        return true;
    }

    private Entry entry(String key) {
        ItemStack stack = books.get(key);
        return stack == null ? null : new Entry(key, stack);
    }

    private void open(Entry book) {
        if (minecraft.player == null) return;
        if (BookLibraryClient.available(minecraft.player)) {
            BookLibraryClient.open(minecraft, book.key(), book.stack(), preferences);
        } else {
            var carried = CarriedBooks.list(minecraft.player).get(book.key());
            if (carried != null) CarriedBookOpening.open(minecraft, carried, preferences);
        }
    }

    private static boolean contains(double x, double y, int left, int top, int w, int h) {
        return x >= left && x < left + w && y >= top && y < top + h;
    }

    private record Entry(String key, ItemStack stack) {}
    private record BookTile(Entry entry, String name, FormattedCharSequence label, Component shortcut) {}
    private record Press(Entry entry, double x, double y) {}
}
