package art.arcane.auram.client.menu;

import art.arcane.auram.books.CarriedBooks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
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
    private static final int CARD_WIDTH = 94;
    private static final int CARD_HEIGHT = 80;
    private static final int CARD_GAP = 6;
    private static final int GRID_TOP = AuramMenu.BAR_HEIGHT + 45;
    private static final int GRID_BOTTOM_INSET = 65;
    private static final int DOCK_BOTTOM_INSET = 13;
    private static final int DOCK_GAP = 3;
    private static final int TEXT = 0xffe2e9f2;
    private static final int SUBTLE_TEXT = 0xffa2b7cb;
    private static final Style BOOK_FONT = Style.EMPTY.withFont(new ResourceLocation("minecraft", "uniform"));
    private static BookPreferences library;

    private final BookPreferences preferences;
    private Map<String, CarriedBooks.Entry> carried = Map.of();
    private List<BookCard> cards = List.of();
    private EditBox search;
    private Press press;
    private boolean dragging;
    private double scroll;
    private double targetScroll;
    private long lastFrame;
    private int refreshTicks;
    private int openingCharacter;
    private long openingKeyTime;

    BooksScreen() {
        super(Component.translatable("gui.auram.menu.books"));
        if (library == null) library = new BookPreferences(FMLPaths.CONFIGDIR.get().resolve("auram-books.json"));
        preferences = library;
    }

    @Override
    protected void init() {
        String query = search == null ? "" : search.getValue();
        int searchWidth = Math.min(280, width - 24);
        search = new EditBox(font, (width - searchWidth) / 2, AuramMenu.BAR_HEIGHT + 12, searchWidth, 22,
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
        refresh();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        search.tick();
        if (++refreshTicks >= 10) {
            refreshTicks = 0;
            refresh();
        }
    }

    void ignoreOpeningKey(int key, int scanCode) {
        String name = GLFW.glfwGetKeyName(key, scanCode);
        if (name != null && name.length() == 1) {
            openingCharacter = name.charAt(0);
            openingKeyTime = System.nanoTime();
        }
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (openingCharacter != 0 && Character.toLowerCase(c) == openingCharacter
                && System.nanoTime() - openingKeyTime < 150_000_000L) {
            openingCharacter = 0;
            return true;
        }
        openingCharacter = 0;
        return super.charTyped(c, modifiers);
    }

    boolean editingText() {
        return search.isFocused();
    }

    boolean useKey(int key, int modifiers) {
        openingCharacter = 0;
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (!cards.isEmpty()) open(cards.get(0).entry());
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
        carried = CarriedBooks.list(minecraft.player);
        filter();
    }

    private void filter() {
        String[] terms = search.getValue().strip().toLowerCase(Locale.ROOT).split("\\s+");
        Map<String, Integer> ranks = new HashMap<>();
        var history = preferences.recent();
        for (int index = 0; index < history.size(); index++) ranks.put(history.get(index), index);
        List<BookCard> updated = new ArrayList<>();
        for (var entry : carried.values()) {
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
                var label = Component.literal(name).withStyle(BOOK_FONT);
                updated.add(new BookCard(entry, name, font.split(label, cardWidth() - 8)));
            }
        }
        updated.sort(Comparator.comparingInt((BookCard card) -> ranks.getOrDefault(card.entry().key(), Integer.MAX_VALUE))
                .thenComparing(BookCard::name, String.CASE_INSENSITIVE_ORDER));
        cards = updated;
        targetScroll = Math.min(targetScroll, maximumScroll());
        scroll = Math.min(scroll, maximumScroll());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        stepScroll();
        int viewportBottom = gridBottom();
        if (viewportBottom > GRID_TOP) {
            graphics.enableScissor(0, GRID_TOP, width, viewportBottom);
            int rowStride = CARD_HEIGHT + CARD_GAP;
            int offset = (int) scroll;
            int start = offset / rowStride * columnCount();
            for (int index = start; index < cards.size(); index++) {
                int x = gridLeft() + index % columnCount() * (cardWidth() + CARD_GAP);
                int y = GRID_TOP + index / columnCount() * rowStride - offset;
                if (y >= viewportBottom) break;
                renderCard(graphics, cards.get(index), x, y,
                        mouseY >= GRID_TOP && mouseY < viewportBottom
                                && contains(mouseX, mouseY, x, y, cardWidth(), CARD_HEIGHT));
            }
            graphics.disableScissor();
            if (cards.isEmpty()) {
                String message = carried.isEmpty() ? "books_empty" : "books_no_results";
                graphics.drawCenteredString(font, Component.translatable("gui.auram.menu." + message),
                        width / 2, (GRID_TOP + viewportBottom) / 2, SUBTLE_TEXT);
            }
        }
        drawScrollbar(graphics);
        drawDock(graphics, mouseX, mouseY);
        super.render(graphics, mouseX, mouseY, partialTick);

        if (dragging && press != null) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 400);
            drawItem(graphics, press.entry().stack(), mouseX, mouseY, 1.8F);
            graphics.pose().popPose();
        } else {
            var hovered = bookAt(mouseX, mouseY);
            int slot = dockIndex(mouseX, mouseY);
            if (hovered != null) graphics.renderTooltip(font, hovered.stack(), mouseX, mouseY);
            else if (slot >= 0 && mouseY < dockTop() + dockSize() / 2 && dockBook(slot) == null) {
                graphics.renderTooltip(font, Component.translatable("gui.auram.menu.books_pin_hint"), mouseX, mouseY);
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

    private void renderCard(GuiGraphics graphics, BookCard card, int x, int y, boolean hovered) {
        int w = cardWidth();
        graphics.fillGradient(x, y, x + w, y + CARD_HEIGHT, hovered ? 0xe0264254 : 0xc0182738,
                hovered ? 0xe0162e41 : 0xc00b1521);
        graphics.renderOutline(x, y, w, CARD_HEIGHT, hovered ? 0xff73d4cd : 0x80435769);
        drawItem(graphics, card.entry().stack(), x + w / 2, y + 26, 2.5F);
        int textY = y + (card.label().size() > 1 ? 51 : 56);
        for (int line = 0; line < Math.min(2, card.label().size()); line++) {
            graphics.drawCenteredString(font, card.label().get(line), x + w / 2, textY + line * 12, TEXT);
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
        int size = dockSize();
        int top = dockTop();
        int left = dockLeft();
        graphics.fill(left - 5, top - 5, width - left + 5, top + size + 5, 0xdb0c1825);
        for (int index = 0; index < BookPreferences.DOCK_SIZE; index++) {
            int x = left + index * (size + DOCK_GAP);
            boolean hovered = contains(mouseX, mouseY, x, top, size, size);
            graphics.fillGradient(x, top, x + size, top + size, hovered ? 0xff284657 : 0xff203043, 0xff111e2d);
            graphics.renderOutline(x, top, size, size, hovered ? 0xff85e1d7 : 0xff3e5669);
            var book = dockBook(index);
            if (book != null) drawItem(graphics, book.stack(), x + size / 2, top + size / 2, Math.min(1.5F, size / 19F));
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 240);
            graphics.drawString(font, Integer.toString(index + 1), x + 3, top + 3, SUBTLE_TEXT);
            graphics.pose().popPose();
        }
    }

    private int gridBottom() {
        return height - GRID_BOTTOM_INSET;
    }

    private int columnCount() {
        return Math.max(1, (width - 24 + CARD_GAP) / (CARD_WIDTH + CARD_GAP));
    }

    private int cardWidth() {
        return Math.min(CARD_WIDTH, Math.max(24, width - 24));
    }

    private int gridLeft() {
        return (width - columnCount() * (cardWidth() + CARD_GAP) + CARD_GAP) / 2;
    }

    private double maximumScroll() {
        int columns = columnCount();
        int rows = (cards.size() + columns - 1) / columns;
        return Math.max(0, rows * (CARD_HEIGHT + CARD_GAP) - CARD_GAP - Math.max(0, gridBottom() - GRID_TOP));
    }

    private int dockSize() {
        return Mth.clamp((width - 44) / BookPreferences.DOCK_SIZE, 10, 42);
    }

    private int dockLeft() {
        return (width - BookPreferences.DOCK_SIZE * (dockSize() + DOCK_GAP) + DOCK_GAP) / 2;
    }

    private int dockTop() {
        return height - DOCK_BOTTOM_INSET - dockSize();
    }

    private int dockIndex(double x, double y) {
        if (y < dockTop() || y >= dockTop() + dockSize() || x < dockLeft()) return -1;
        int localX = (int) (x - dockLeft());
        int stride = dockSize() + DOCK_GAP;
        int index = localX / stride;
        return index < BookPreferences.DOCK_SIZE && localX % stride < dockSize() ? index : -1;
    }

    private CarriedBooks.Entry dockBook(int slot) {
        String key = preferences.pinned(slot);
        return key == null ? null : carried.get(key);
    }

    private CarriedBooks.Entry bookAt(double x, double y) {
        int dock = dockIndex(x, y);
        if (dock >= 0) return dockBook(dock);
        if (y < GRID_TOP || y >= gridBottom() || x < gridLeft()) return null;
        int stride = cardWidth() + CARD_GAP;
        int localX = (int) (x - gridLeft());
        int localY = (int) (y - GRID_TOP) + (int) scroll;
        int column = localX / stride;
        int row = localY / (CARD_HEIGHT + CARD_GAP);
        if (column >= columnCount() || localX % stride >= cardWidth()
                || localY % (CARD_HEIGHT + CARD_GAP) >= CARD_HEIGHT) return null;
        int index = row * columnCount() + column;
        return index < cards.size() ? cards.get(index).entry() : null;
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
            if (slot >= 0 && carried.containsKey(entry.key())) preferences.pin(slot, entry.key());
        } else {
            var released = bookAt(x, y);
            if (released != null && released.key().equals(entry.key())) open(entry);
        }
        dragging = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (y < GRID_TOP || y >= gridBottom()) return false;
        targetScroll = Mth.clamp(targetScroll - delta * 48, 0, maximumScroll());
        return true;
    }

    private void open(CarriedBooks.Entry book) {
        CarriedBookOpening.open(minecraft, book, preferences);
    }

    private static boolean contains(double x, double y, int left, int top, int w, int h) {
        return x >= left && x < left + w && y >= top && y < top + h;
    }

    private record BookCard(CarriedBooks.Entry entry, String name, List<FormattedCharSequence> label) {}
    private record Press(CarriedBooks.Entry entry, double x, double y) {}
}
